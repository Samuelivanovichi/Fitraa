import React, { useMemo } from "react";
import Svg, { Rect } from "react-native-svg";

// Standard ISO/IEC 18004 QR Code Encoder (Byte mode, ECC Level M, Version 2 & 3)
// Version 2-M: 25x25 modules, 28 data codewords (26 bytes max), 16 EC codewords, 1 block
// Version 3-M: 29x29 modules, 44 data codewords (42 bytes max), 26 EC codewords, 1 block

const GF_EXP = new Uint8Array(512);
const GF_LOG = new Uint8Array(256);
(() => {
  let x = 1;
  for (let i = 0; i < 255; i++) {
    GF_EXP[i] = x;
    GF_LOG[x] = i;
    x <<= 1;
    if (x & 0x100) x ^= 0x11d;
  }
  for (let i = 255; i < 512; i++) {
    GF_EXP[i] = GF_EXP[i - 255];
  }
})();

function gfMul(a: number, b: number): number {
  if (a === 0 || b === 0) return 0;
  return GF_EXP[GF_LOG[a] + GF_LOG[b]];
}

function rsGeneratorPoly(degree: number): number[] {
  let poly = [1];
  for (let i = 0; i < degree; i++) {
    const next = new Array(poly.length + 1).fill(0);
    const root = GF_EXP[i];
    for (let j = 0; j < poly.length; j++) {
      next[j] ^= poly[j];
      next[j + 1] ^= gfMul(poly[j], root);
    }
    poly = next;
  }
  return poly;
}

function rsComputeEcc(data: number[], ecLen: number): number[] {
  const gen = rsGeneratorPoly(ecLen);
  const res = new Array(ecLen).fill(0);
  for (const byte of data) {
    const factor = byte ^ res[0];
    res.shift();
    res.push(0);
    if (factor !== 0) {
      for (let i = 0; i < ecLen; i++) {
        res[i] ^= gfMul(gen[i + 1], factor);
      }
    }
  }
  return res;
}

function utf8Bytes(str: string): number[] {
  const out: number[] = [];
  for (let i = 0; i < str.length; i++) {
    const c = str.charCodeAt(i);
    if (c < 0x80) {
      out.push(c);
    } else if (c < 0x800) {
      out.push(0xc0 | (c >> 6), 0x80 | (c & 0x3f));
    } else {
      out.push(0xe0 | (c >> 12), 0x80 | ((c >> 6) & 0x3f), 0x80 | (c & 0x3f));
    }
  }
  return out;
}

function buildQrMatrix(text: string): boolean[][] {
  const raw = utf8Bytes(text).slice(0, 42);
  const version = raw.length <= 26 ? 2 : 3;
  const size = version === 2 ? 25 : 29;
  const dataCap = version === 2 ? 28 : 44;
  const ecLen = version === 2 ? 16 : 26;
  const alignCenter = version === 2 ? 18 : 22;

  // Build bit buffer: 4-bit mode (0100 = Byte), 8-bit length, payload, terminator
  const bits: number[] = [];
  const pushBits = (val: number, len: number) => {
    for (let i = len - 1; i >= 0; i--) {
      bits.push((val >> i) & 1);
    }
  };
  pushBits(0b0100, 4);
  pushBits(raw.length, 8);
  for (const b of raw) pushBits(b, 8);

  const maxBits = dataCap * 8;
  for (let i = 0; i < 4 && bits.length < maxBits; i++) bits.push(0);
  while (bits.length % 8 !== 0) bits.push(0);

  const dataCw: number[] = [];
  for (let i = 0; i < bits.length; i += 8) {
    let b = 0;
    for (let j = 0; j < 8; j++) b = (b << 1) | bits[i + j];
    dataCw.push(b);
  }
  const padBytes = [0xec, 0x11];
  let padIdx = 0;
  while (dataCw.length < dataCap) {
    dataCw.push(padBytes[padIdx % 2]);
    padIdx++;
  }

  const eccCw = rsComputeEcc(dataCw, ecLen);
  const allCw = [...dataCw, ...eccCw];

  // Grid: null = unassigned, true = dark, false = light
  const grid: (boolean | null)[][] = Array.from({ length: size }, () =>
    Array<boolean | null>(size).fill(null)
  );
  const isFn: boolean[][] = Array.from({ length: size }, () =>
    Array<boolean>(size).fill(false)
  );

  const setFn = (r: number, c: number, dark: boolean) => {
    if (r < 0 || c < 0 || r >= size || c >= size) return;
    grid[r][c] = dark;
    isFn[r][c] = true;
  };

  // Finder patterns + separators
  const drawFinder = (top: number, left: number) => {
    for (let dr = -1; dr <= 7; dr++) {
      for (let dc = -1; dc <= 7; dc++) {
        const r = top + dr;
        const c = left + dc;
        if (r < 0 || c < 0 || r >= size || c >= size) continue;
        const inOuter = dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6;
        const onBorder = dr === 0 || dr === 6 || dc === 0 || dc === 6;
        const inCore = dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4;
        setFn(r, c, inOuter && (onBorder || inCore));
      }
    }
  };
  drawFinder(0, 0);
  drawFinder(0, size - 7);
  drawFinder(size - 7, 0);

  // Alignment pattern
  for (let dr = -2; dr <= 2; dr++) {
    for (let dc = -2; dc <= 2; dc++) {
      const dist = Math.max(Math.abs(dr), Math.abs(dc));
      setFn(alignCenter + dr, alignCenter + dc, dist !== 1);
    }
  }

  // Timing patterns
  for (let i = 8; i < size - 8; i++) {
    if (!isFn[6][i]) setFn(6, i, i % 2 === 0);
    if (!isFn[i][6]) setFn(i, 6, i % 2 === 0);
  }

  // Dark module
  setFn(size - 8, 8, true);

  // Reserve format info cells (ECC M = 00, Mask 0 = 000 -> format bits = 0x5412)
  // Precomputed BCH(15,5) masked format string for EC=M(00), Mask=0(000): 101010000010010
  const FORMAT_M_MASK0 = 0b101010000010010;
  const fmtBit = (idx: number) => ((FORMAT_M_MASK0 >> (14 - idx)) & 1) === 1;

  // Format around top-left
  const tlCoords: [number, number][] = [
    [8, 0], [8, 1], [8, 2], [8, 3], [8, 4], [8, 5], [8, 7], [8, 8],
    [7, 8], [5, 8], [4, 8], [3, 8], [2, 8], [1, 8], [0, 8],
  ];
  for (let i = 0; i < 15; i++) {
    const [r, c] = tlCoords[i];
    setFn(r, c, fmtBit(i));
  }
  // Format around bottom-left & top-right
  for (let i = 0; i < 7; i++) {
    setFn(size - 1 - i, 8, fmtBit(i));
  }
  for (let i = 7; i < 15; i++) {
    setFn(8, size - 15 + i, fmtBit(i));
  }

  // Place data + ECC bits in zigzag order with Mask 0: (r + c) % 2 === 0
  let bitIdx = 0;
  const totalBits = allCw.length * 8;
  let goingUp = true;
  for (let col = size - 1; col >= 1; col -= 2) {
    if (col === 6) col = 5;
    for (let step = 0; step < size; step++) {
      const r = goingUp ? size - 1 - step : step;
      for (let dc = 0; dc < 2; dc++) {
        const c = col - dc;
        if (isFn[r][c]) continue;
        let bit = false;
        if (bitIdx < totalBits) {
          const cw = allCw[bitIdx >> 3];
          bit = ((cw >> (7 - (bitIdx & 7))) & 1) === 1;
          bitIdx++;
        }
        const masked = (r + c) % 2 === 0 ? !bit : bit;
        grid[r][c] = masked;
      }
    }
    goingUp = !goingUp;
  }

  return grid.map((row) => row.map((v) => Boolean(v)));
}

interface QrCodeSvgProps {
  value: string;
  size?: number;
  color?: string;
  backgroundColor?: string;
}

export function QrCodeSvg({
  value,
  size = 188,
  color = "#09090B",
  backgroundColor = "#FFFFFF",
}: QrCodeSvgProps) {
  const matrix = useMemo(() => buildQrMatrix(value || "FITRAA"), [value]);
  const quiet = 3;
  const count = matrix.length + quiet * 2;
  const cell = size / count;

  return (
    <Svg width={size} height={size} viewBox={`0 0 ${size} ${size}`}>
      <Rect x={0} y={0} width={size} height={size} rx={12} fill={backgroundColor} />
      {matrix.map((row, r) =>
        row.map((dark, c) =>
          dark ? (
            <Rect
              key={`${r}-${c}`}
              x={(c + quiet) * cell}
              y={(r + quiet) * cell}
              width={cell + 0.15}
              height={cell + 0.15}
              fill={color}
            />
          ) : null
        )
      )}
    </Svg>
  );
}
