# 洛汐桌宠

一个离线的小桌宠，浮在安卓桌面和其他应用上面陪你。不联网、不花钱，小脑瓜是关键字＋台词表。

## 怎么用

1. 打开 App → 点「开启桌宠」，按提示允许「显示在其他应用上层」（悬浮窗权限）
2. 小洛汐出现在桌面上：可拖动；点一下会挥手、说一句话
3. 长按出菜单：说句话（关键字聊天）、摸摸头、挥手、去睡觉、吃个饭、放个烟花、放大／缩小、安静一会儿、退出桌宠
4. 首页有「控制面板」当遥控器：挥手、摸摸头、吃饭、烟花、睡觉/叫醒、放大/缩小、安静切换、原地不动切换、退出
5. 待机时小洛汐会自己在屏幕上慢慢溜达，方向随机、上下左右斜着走（碰到边就掉头）；不想它乱走时长按或在控制面板点「原地不动」
4. 通知栏有常驻通知（Android 8+ 前台服务必需），里面也能退出

## 小脑瓜

台词都在 `app/src/main/assets/pet/rules.json`：点一下、摸摸头、拖拽、睡觉、吃饭、安静，还有关键字对照表（在干嘛、吃饭了吗、晚安、早安、你好、摸摸、累、喜欢、加油、再见……），认不出的就随机回一句口头禅。

## 素材来源

小洛汐的动画素材（待机呼吸、点击挥手、睡觉、吃饭、鞠躬、烟花）来自开源项目
[Bai-Cute/big-blue-fish-desktop-pet](https://github.com/Bai-Cute/big-blue-fish-desktop-pet) 的 `docs/images/`，
按 MIT + NO CLAUDE License (MITNC-1.0) 使用，许可全文见 [LICENSE](LICENSE)。

本项目为非官方衍生用法，与原作者无关；动画素材版权归原作者 Bai-Cute 所有。

## 结构

- `app/src/main/java/com/sx2769/luoxipet/MainActivity.java` 入口页
- `app/src/main/java/com/sx2769/luoxipet/PetService.java` 前台服务＋透明悬浮窗＋菜单
- `app/src/main/java/com/sx2769/luoxipet/PetView.java` 画小人和气泡、处理触摸拖动
- `app/src/main/assets/pet/` 动画 GIF 与台词 rules.json

## 构建

推送到 GitHub，GitHub Actions 自动打包 debug APK：Actions → 构建 APK → Artifacts → `luoxi-pet-debug-apk`。
