# 患者问诊语音

使用腾讯云 TextToVoice（2019-08-23）将患者开场白和 AI 回复合成为 MP3。百炼继续负责文字回答。本功能不包含麦克风识别。

## 配置

配置键位于 `src/main/resources/application.yml` 的 `simcare.tencent-tts`，支持环境变量 `SIMCARE_TENCENT_SECRET_ID`、`SIMCARE_TENCENT_SECRET_KEY`、`SIMCARE_TENCENT_APP_ID`。本机实际凭据保存在后端运行目录下的 `application.yml`（已加入 Git 忽略）；Spring Boot 自动加载该外部配置。禁止提交实际凭据或打包到前端。

默认大模型聊天男声飞镜 501005、女声月华 501004，按案例患者性别选择；可以修改 male-voice/female-voice。AppId 保留为账户配置；API 3.0 使用 SecretId/SecretKey 签名，不接受 AppId 参数。

## 接口

`POST /api/v1/cases/{id}/practice/speech`

- 登录及案例访问权限校验沿用 CaseService.detail。
- 请求 `{ "text": "医生您好" }`，必填，最多 120 个 UTF-16 码元。
- 成功使用 ApiResponse 包装 `{ "audio": "base64 MP3" }`。
- 400：参数错误；403/404：无案例权限或案例不存在；429：服务繁忙或超过每用户每分钟 60 段；502：腾讯云合成/网络失败；503：未配置或额度不足。
- 仅请求固定域名 tts.tencentcloudapi.com，TC3-HMAC-SHA256 签名，连接 5 秒、读取 20 秒超时，最多 8 个并发合成。
- 不记录密钥、Authorization、音频或患者文本到服务日志，只记录供应商错误码和 RequestId。

## 播放

进入练习的用户点击用于解锁 Web Audio；默认朗读患者首句话和新的 AI 回答。回复先显示文字，再开始语音合成。长文本按句子/长度分段依次朗读，完整保留文字，重复播放复用当前组件内最多 80 段音频缓存。

语音条支持播放/停止。统一关闭语音会停止当前音频并取消前端请求，之后新回复不触发合成；后端已发出的云请求不一定能取消。离开页面销毁缓存并停止声音。浏览器阻止自动播放时提示点击语音条开启播放。语音错误不影响文字问诊。

## 验证

常规后端测试：`mvnw.cmd -Dtest=TencentSpeechTest test`（真实云调用默认跳过）。
可选真实调用：`mvnw.cmd -Dtest=TencentSpeechTest#liveTencentSynthesis -Dsimcare.tts.live=true test`，只合成一条虚构问候，不打印凭据。

2026-11-23 实际请求已到达腾讯云，但返回 UnsupportedOperation.PkgExhausted。需账户有对应音色可用额度或计费能力后重新验证；当前不能声称真实音频已合成成功。

官方接口：https://cloud.tencent.com/document/api/1073/37995
签名：https://cloud.tencent.com/document/api/555/30995
音色：https://cloud.tencent.com/document/product/1073/92668

2026-11-23 切换大模型音色后，飞镜 501005 和月华 501004 实际合成均成功，分别返回 11520 和 12816 字节音频。此前 PkgExhausted 为原精品音色调用结果。
