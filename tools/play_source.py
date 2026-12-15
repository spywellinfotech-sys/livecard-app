"""Turn ci/MainActivity.java into the Google Play version.

Usage: python3 tools/play_source.py <in.java> <out.java>
- PLAY flag -> true
- lines between //PLAY-CUT-START and //PLAY-CUT-END are dropped (call log, APK self-update)
- /*PLAY-ONLY ... PLAY-ONLY*/ blocks are opened (Play in-app update)
"""
import sys
src, dst = sys.argv[1], sys.argv[2]
out, cut = [], False
for line in open(src).read().split('\n'):
    t = line.strip()
    if t.startswith('//PLAY-CUT-START'):
        assert not cut; cut = True; continue
    if t.startswith('//PLAY-CUT-END'):
        assert cut; cut = False; continue
    if cut or t in ('/*PLAY-ONLY', 'PLAY-ONLY*/'):
        continue
    out.append(line)
assert not cut
s = '\n'.join(out)
assert s.count('static final boolean PLAY = false; // PLAY-FLAG') == 1
s = s.replace('static final boolean PLAY = false; // PLAY-FLAG', 'static final boolean PLAY = true;')
for bad in ('READ_CALL_LOG', 'CallLog.Calls', 'installApk', 'downloadUpdate', 'PLAY-ONLY', 'PLAY-CUT'):
    assert bad not in s, bad
open(dst, 'w').write(s)
print('Play source written:', dst)
