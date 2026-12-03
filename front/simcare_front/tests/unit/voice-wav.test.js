import {it,expect} from 'vitest';
import {encodeWav} from '../../src/shared/components/voice-wav';
it('encodes 48k samples as mono 16k PCM WAV',()=>{const audio=encodeWav([new Float32Array(48000).fill(.5)],48000);const bytes=Uint8Array.from(globalThis.atob(audio),c=>c.charCodeAt(0));const view=new DataView(bytes.buffer);expect(bytes.length).toBe(32044);expect(view.getUint32(24,true)).toBe(16000);expect(view.getUint16(22,true)).toBe(1);expect(view.getUint32(40,true)).toBe(32000);expect(view.getInt16(44,true)).toBe(16383);});
