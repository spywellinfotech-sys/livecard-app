#!/usr/bin/env python3
"""LiveCard APK signing key (private, never stored in this repo).

The private key is derived at build time from the GitHub Actions secret
LC_SIGN_PHRASE (a long pass phrase that only the owner knows). Only the
public certificate (ci/signing/new_cert.pem) and the rotation proof
(ci/signing/lineage.bin) live in the repo.

Usage:
  lc_key.py derive <out.pk8>          private key (PKCS#8 DER) from LC_SIGN_PHRASE
  lc_key.py newcert <key.pk8> <out.pem>  one-time: self-signed certificate
  lc_key.py check <key.pk8> <cert.pem>   key and certificate belong together
  lc_key.py ok                         exit 0 if LC_SIGN_PHRASE is long enough
"""
import datetime, hashlib, os, sys, unicodedata

MIN_LEN = 20
SALT = b"livecard-apk-signing-key-v1"


def phrase():
    p = unicodedata.normalize("NFC", os.environ.get("LC_SIGN_PHRASE", "")).strip()
    return p


def derive(out):
    from cryptography.hazmat.primitives.asymmetric import ec
    from cryptography.hazmat.primitives import serialization
    p = phrase()
    if len(p) < MIN_LEN:
        sys.exit("LC_SIGN_PHRASE is missing or shorter than %d characters" % MIN_LEN)
    seed = hashlib.scrypt(p.encode("utf-8"), salt=SALT, n=2**17, r=8, p=1, maxmem=2**28, dklen=64)
    n = 0xFFFFFFFF00000000FFFFFFFFFFFFFFFFBCE6FAADA7179E84F3B9CAC2FC632551  # P-256 order
    d = int.from_bytes(seed, "big") % (n - 1) + 1
    key = ec.derive_private_key(d, ec.SECP256R1())
    der = key.private_bytes(serialization.Encoding.DER, serialization.PrivateFormat.PKCS8,
                            serialization.NoEncryption())
    fd = os.open(out, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    with os.fdopen(fd, "wb") as f:
        f.write(der)


def load_key(path):
    from cryptography.hazmat.primitives import serialization
    return serialization.load_der_private_key(open(path, "rb").read(), None)


def pub_der(k):
    from cryptography.hazmat.primitives import serialization
    return k.public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)


def newcert(keypath, out):
    from cryptography import x509
    from cryptography.x509.oid import NameOID
    from cryptography.hazmat.primitives import hashes, serialization
    key = load_key(keypath)
    name = x509.Name([
        x509.NameAttribute(NameOID.COMMON_NAME, "LiveCard"),
        x509.NameAttribute(NameOID.ORGANIZATION_NAME, "SpyWell InfoTech"),
        x509.NameAttribute(NameOID.COUNTRY_NAME, "IN"),
    ])
    start = datetime.datetime(2026, 12, 15, tzinfo=datetime.timezone.utc)
    cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name)
            .public_key(key.public_key()).serial_number(x509.random_serial_number())
            .not_valid_before(start).not_valid_after(start.replace(year=2066))
            .sign(key, hashes.SHA256()))
    open(out, "wb").write(cert.public_bytes(serialization.Encoding.PEM))
    print("new cert SHA-256:", hashlib.sha256(cert.public_bytes(serialization.Encoding.DER)).hexdigest())


def check(keypath, certpath):
    from cryptography import x509
    from cryptography.hazmat.primitives import serialization
    cert = x509.load_pem_x509_certificate(open(certpath, "rb").read())
    if pub_der(cert.public_key()) != pub_der(load_key(keypath).public_key()):
        sys.exit("LC_SIGN_PHRASE does not match ci/signing/new_cert.pem (wrong pass phrase)")
    print("cert SHA-256:", hashlib.sha256(cert.public_bytes(serialization.Encoding.DER)).hexdigest())


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else ""
    if cmd == "derive":
        derive(sys.argv[2])
    elif cmd == "newcert":
        newcert(sys.argv[2], sys.argv[3])
    elif cmd == "check":
        check(sys.argv[2], sys.argv[3])
    elif cmd == "ok":
        sys.exit(0 if len(phrase()) >= MIN_LEN else 1)
    else:
        sys.exit(__doc__)
