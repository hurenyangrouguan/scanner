# 发布签名说明

仓库默认不提交正式签名密钥。本目录中的 `lumina-release.jks` 与 `keystore.properties` 仅用于本地演示构建，已被 `.gitignore` 忽略。

自行构建发布版时，可生成新的密钥并写入 `keystore.properties`（格式见下方），Gradle 会自动读取；缺少该文件时 release 构建会回退到 debug 签名，仅用于本地验证。

```properties
storeFile=signing/your-release.jks
storePassword=你的密钥库口令
keyAlias=你的别名
keyPassword=你的密钥口令
```
