# 训练节拍 · 在线锻炼素材库

该目录与 App 更新清单分离。每份计划是可编辑的训练副本；用户本地照片、计划、设置均不会上传。

## 已有素材
- [Marina 20分钟室内健走](marina-20min-walking/README.md)：68 段，20 个实际动作截图，20:15（全部 100 BPM；55 段 15 秒、13 段 30 秒）。

- [Marina 30分钟健走 · 高抬腿加强](marina-30min-knee-walking/README.md)：88 段，30:00，全部 100 BPM；14 段高抬腿类动作，共 7 分钟。

## 发布格式（schemaVersion 1）
- `index.json`：列表，每项提供 `id`、`name`、`description`、`seconds`、`moveCount`、`path`、`size`、`sha256` 和来源链接。
- `index.sig`：使用训练节拍原 APK 签名证书对应的私钥，对 `index.json` 原始 UTF-8 字节做 SHA256withRSA 签名，以 Base64 保存。
- `<id>/plan.json`：动作数组（`name`、`note`、`seconds`、`bpm`、`rest`、`photo`、`image`），附时长、来源及照片大小、SHA-256，动作由用户导入后可编辑。
- `<id>/photos/`：实际动作 JPEG 截图；重复动作可以引用同一图。
- `<id>/timeline.csv`：训练时间轴及原视频时间轴供人工复核（如果来自视频）。

添加新素材后，要更新目录索引中的长度和 SHA-256，运行 `python3 scripts/validate-materials.py`，然后用原签名密钥运行 `scripts/sign-materials.sh`，最后将目录和索引、签名一起提交。**不提交私有签名密钥文件、密码或视频音轨。**

素材是数据，不提供可执行代码；照片和 JSON 都有大小限制及 SHA-256 校验。App v1.2.0 起支持同步：计划 → 在线素材库 → 选择训练 → 导入训练。导入后训练和图片可离线使用，原有训练计划不受影响。v1.1.0 及更早版本需先通过设置 → 检查应用更新完成覆盖升级。
