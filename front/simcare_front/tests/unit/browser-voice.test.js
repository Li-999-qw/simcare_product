import {it,expect,vi,afterEach} from 'vitest';
import {mount} from '@vue/test-utils';
import VoiceInputButton from '../../src/shared/components/VoiceInputButton.vue';
let wrapper;
class Recognition{start(){this.onstart();}stop(){const result=[{transcript:'请问哪里不舒服？'}];result.isFinal=true;this.onresult({results:[result]});this.onend();}abort(){}}
afterEach(()=>{wrapper?.unmount();vi.unstubAllGlobals();});
it('fills transcript on release without uploading audio',async()=>{vi.stubGlobal('isSecureContext',true);vi.stubGlobal('SpeechRecognition',Recognition);const fetch=vi.fn();vi.stubGlobal('fetch',fetch);wrapper=mount(VoiceInputButton);await wrapper.find('button').trigger('pointerdown');expect(wrapper.emitted('text')).toBeUndefined();await wrapper.find('button').trigger('pointerup');expect(wrapper.emitted('text')[0]).toEqual(['请问哪里不舒服？']);expect(fetch).not.toHaveBeenCalled();});
it('cancels without text',async()=>{vi.stubGlobal('isSecureContext',true);vi.stubGlobal('SpeechRecognition',Recognition);wrapper=mount(VoiceInputButton);await wrapper.find('button').trigger('pointerdown');await wrapper.find('button').trigger('pointercancel');expect(wrapper.emitted('text')).toBeUndefined();});
it('reports unsupported browsers',async()=>{vi.stubGlobal('SpeechRecognition',undefined);vi.stubGlobal('webkitSpeechRecognition',undefined);wrapper=mount(VoiceInputButton);await wrapper.find('button').trigger('pointerdown');expect(wrapper.get('[role=alert]').text()).toContain('未提供语音识别');});
