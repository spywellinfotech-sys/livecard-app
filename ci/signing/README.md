# App signing (LiveCard APK)

- Android 8 and older: signed with the old key `ci/debug.keystore` (public, kept only so old installs can still update).
- Android 9 and newer: signed with the LiveCard private key, through APK key rotation (`lineage.bin`).
  After one update, phones refuse fake updates signed with the old public key.
- The private key is never stored here. It is derived at build time from the GitHub Actions secret
  `LC_SIGN_PHRASE` (a long pass phrase only the owner keeps). See `tools/lc_key.py` and `tools/lc_sign.sh`.
- `new_cert.pem` and `lineage.bin` are made by the first build that has the secret, and committed by it.
  Never delete or replace them: phones that already updated would reject every later APK.
- If the secret goes missing after that, the build stops instead of publishing an APK phones would reject.
