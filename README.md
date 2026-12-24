# 训练节拍 / Training Beat

原生 Android 健身间歇计时器，适合追剧或听音乐时训练。Android 8.0 (API 26) 及以上。

## 功能
- 多个本地训练计划；动作可排序、复制、删除；图片、文字、时长、休息和 BPM 可逐项设置。每轮末尾可休息，最后一轮最后一个动作无额外休息。
- 单调时钟计时、后台前台服务、通知栏暂停/继续、下一项和停止；画中画训练小窗显示当前和下一项。
- 每分钟打拍，0 BPM 关闭；动作切换、提前提醒和完成提示均使用独立预制音效；音效不主动请求音频焦点，以便与视频/音乐共存。
- 追剧模式不启动音乐；音乐模式可打开网易云官方 Android 客户端，可保存官方歌单分享链接；实际音乐在网易云中选择和播放。不会访问网易云登录、私有歌曲或绕过版权控制。
- 应用内更新：设置页查询 GitHub 仓库根目录的签名 update.json，显示版本和更新说明；App 内进度下载，校验 SHA-256、安装包包名、版本及签名后，由 Android 系统确认覆盖安装。
- 所有输入的训练计划、照片、偏好均保存在设备本地，没有上传到 GitHub。

## 构建
使用 Android Studio（Android Gradle Plugin 8.7.3，compileSdk 35）打开本目录，或使用 Android SDK Build Tools 和 JDK：
```sh
export ANDROID_SDK_ROOT=/path/to/android-sdk
export KEYSTORE=/private/path/training-beat.jks
export KEY_ALIAS=trainingbeat
export KEYSTORE_PASS='你的本地密码'
./scripts/build.sh
```
APK 输出：`build/TrainingBeat-v<versionName>.apk`。
**切勿将签名文件或密码提交到 Git。** 更新必须使用初次 APK 的同一证书，并递增 versionCode、versionName（Manifest 与 Gradle 中的版本参数保持一致）。运行准备发布脚本时，将使用同一份私有签名密钥对更新清单签名。

## 发布在线更新
创建独立公开仓库（默认 `kiarabaaa-droid/TrainingBeat-Updates`），在本地使用同一个 APK 签名证书构建并运行：
```sh
./scripts/build.sh
./scripts/prepare-release.sh "本次更新说明"
```
发布根目录 `update.json` 和清单引用的 `releases/TrainingBeat-v*.apk`。必须在同一次提交中同步更新文件和清单，不要将私有签名文件、密码或本地构建目录上传。v1.0.0 能读取兼容字段，但会跳转浏览器；v1.1.0 起可直接在 App 内校验、下载并安装。

**版本发布规则：** APK 与清单使用相同签名，versionCode 逐版递增。用户在 App 中选择安装后，Android 仍必须进行系统确认；第一次从 App 安装时可能要允许“安装未知应用”。无需卸载旧版，训练数据保留。GitHub 私有仓库不能直接被无登录 App 查询。默认读取 HTTPS 的 raw.githubusercontent.com，不主动访问其它域名。

## 测试
```sh
javac -d /tmp/training-test app/src/main/java/com/kiara/trainingbeat/TimerCore.java tests/TimerCoreTest.java
java -cp /tmp/training-test com.kiara.trainingbeat.TimerCoreTest
```
验证计时、暂停恢复、跳转、超时跨阶段、完成状态。

## 设备注意事项
Android 13+ 需允许通知才能从通知栏直接控制；部分系统需要允许画中画、后台活动。Android 系统强行终止 App 或用户强制停止时，计时不能保证继续；调低提示音或媒体音量可能使提示不明显。网易云/视频客户端各自的播放和音频策略也可能影响混音。
