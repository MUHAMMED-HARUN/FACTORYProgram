/**
 * كاتب ZIP صافي بدون أي مكتبات خارجية (يعمل Offline وعلى GitHub Pages).
 * يستخدم طريقة STORE (0) مع CRC32 ودعم أسماء UTF-8 (متوافق مع Java ZipInputStream و Windows Explorer).
 */
window.ZipWriter = (() => {
  const crcTable = new Uint32Array(256);
  for (let i = 0; i < 256; i++) {
    let c = i;
    for (let j = 0; j < 8; j++) c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
    crcTable[i] = c >>> 0;
  }

  function crc32(bytes) {
    let c = 0xFFFFFFFF;
    for (let i = 0; i < bytes.length; i++) {
      c = crcTable[(c ^ bytes[i]) & 0xFF] ^ (c >>> 8);
    }
    return (c ^ 0xFFFFFFFF) >>> 0;
  }

  const encoder = new TextEncoder();

  function u16(v) { return [v & 0xFF, (v >>> 8) & 0xFF]; }
  function u32(v) { return [v & 0xFF, (v >>> 8) & 0xFF, (v >>> 16) & 0xFF, (v >>> 24) & 0xFF]; }

  function dataUrlToBytes(dataUrl) {
    const comma = dataUrl.indexOf(',');
    const mimeMatch = dataUrl.match(/^data:image\/([a-zA-Z0-9+.-]+);base64,/);
    let ext = 'jpg';
    if (mimeMatch) {
      const m = mimeMatch[1].toLowerCase();
      ext = m === 'jpeg' ? 'jpg' : (['png', 'webp', 'jpg'].includes(m) ? m : 'jpg');
    }
    const b64 = comma >= 0 ? dataUrl.slice(comma + 1) : dataUrl;
    const bin = atob(b64.replace(/\s+/g, ''));
    const bytes = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
    return { bytes, ext };
  }

  function build(entries) {
    const localParts = [];
    const centralParts = [];
    let offset = 0;

    for (const entry of entries) {
      const nameBytes = encoder.encode(entry.name.replace(/\\/g, '/'));
      const dataBytes = entry.bytes instanceof Uint8Array
        ? entry.bytes
        : encoder.encode(String(entry.text ?? ''));
      const crc = crc32(dataBytes);
      const size = dataBytes.length;

      // Local File Header
      const localHeader = new Uint8Array([
        0x50, 0x4B, 0x03, 0x04, // signature
        ...u16(20),             // version needed
        ...u16(0x0800),         // UTF-8 flag
        ...u16(0),              // compression: STORE
        ...u16(0), ...u16(0),   // mod time/date
        ...u32(crc),
        ...u32(size),
        ...u32(size),
        ...u16(nameBytes.length),
        ...u16(0)               // extra len
      ]);
      localParts.push(localHeader, nameBytes, dataBytes);

      // Central Directory Header
      const cdHeader = new Uint8Array([
        0x50, 0x4B, 0x01, 0x02, // signature
        ...u16(20),             // version made by
        ...u16(20),             // version needed
        ...u16(0x0800),         // UTF-8 flag
        ...u16(0),              // compression: STORE
        ...u16(0), ...u16(0),   // mod time/date
        ...u32(crc),
        ...u32(size),
        ...u32(size),
        ...u16(nameBytes.length),
        ...u16(0),              // extra len
        ...u16(0),              // comment len
        ...u16(0),              // disk start
        ...u16(0),              // internal attr
        ...u32(0),              // external attr
        ...u32(offset)          // local header offset
      ]);
      centralParts.push(cdHeader, nameBytes);

      offset += localHeader.length + nameBytes.length + dataBytes.length;
    }

    const cdSize = centralParts.reduce((s, p) => s + p.length, 0);
    const eocd = new Uint8Array([
      0x50, 0x4B, 0x05, 0x06, // signature
      ...u16(0), ...u16(0),   // disk numbers
      ...u16(entries.length),
      ...u16(entries.length),
      ...u32(cdSize),
      ...u32(offset),
      ...u16(0)               // comment len
    ]);

    return new Blob([...localParts, ...centralParts, eocd], { type: 'application/zip' });
  }

  return { build, dataUrlToBytes };
})();
