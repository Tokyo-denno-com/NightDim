# 320x180 のバナー（暗い地に三日月）を標準ライブラリだけで描く
import zlib, struct, sys
W, H = 320, 180
bg = (14, 14, 18); moon = (255, 176, 64)
cx, cy, r = 160, 90, 52      # 月
ox, oy, orr = 182, 74, 46    # 欠かす円
rows = []
for y in range(H):
    row = bytearray([0])
    for x in range(W):
        # 4x4 のサブサンプルで縁をなめらかに
        hit = 0
        for sy in range(4):
            for sx in range(4):
                px, py = x + (sx + .5) / 4, y + (sy + .5) / 4
                if (px-cx)**2 + (py-cy)**2 <= r*r and (px-ox)**2 + (py-oy)**2 > orr*orr:
                    hit += 1
        a = hit / 16
        row += bytes(round(bg[i]*(1-a) + moon[i]*a) for i in range(3))
    rows.append(bytes(row))
raw = b''.join(rows)
def chunk(t, d): return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)
png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', W, H, 8, 2, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
open(sys.argv[1], 'wb').write(png)
