# Une los programas de Intel y Apple Silicon en uno solo.
import struct, sys
a, b, o = (open(sys.argv[1], 'rb').read(), open(sys.argv[2], 'rb').read(), sys.argv[3])
AL = 14; pos = 1 << AL; cab = struct.pack('>II', 0xcafebabe, 2); cuerpo = b''
for (cpu, sub), d in (((0x01000007, 3), a), ((0x0100000c, 0), b)):
    assert d[:4] == b'\xcf\xfa\xed\xfe' and struct.unpack('<I', d[4:8])[0] == cpu
    cab += struct.pack('>IIIII', cpu, sub, pos, len(d), AL)
    cuerpo += d + b'\0' * (-len(d) % (1 << AL)); pos += len(d) + (-len(d) % (1 << AL))
open(o, 'wb').write(cab + b'\0' * ((1 << AL) - len(cab)) + cuerpo)
