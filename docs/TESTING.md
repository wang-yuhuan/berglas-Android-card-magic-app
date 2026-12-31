# 测试清单 / Testing checklist

- 小幅下拉时盒体跟手，松开后回位，未取牌。达到门槛后退盒。
  A short pull returns the sleeve to its starting position and leaves the deck boxed.
- 开盒前长按底部 ◇ 能打开设置。退盒开始后，长按空白处、原底部位置和沿顶部滑动均不能进入设置。
  Check the settings entry before extraction. After extraction starts, long presses and the former top swipe must leave settings closed.
- 关闭双击展牌时，双击空白处不应移动牌，拖动和翻牌仍然有效。
  With spreading disabled, verify that cards remain interactive and blank table gestures have no effect.
- 展牌中途点击不会翻牌，动画结束后检查最后一排、移出屏幕的牌及牌面。
  Check that touches during the deal do not reveal cards. Inspect the last row, recovered cards and faces.
- 开盒前后背景一致，牌盒平滑向下移出。
  Background remains consistent; sleeve moves downward smoothly.
- 单击不翻牌，单指双击翻牌，快速操作不重复触发动画。
  Single taps do not reveal; single-finger double-taps do, without duplicate animations.
- 正反面牌均能拖动并保留位置，活动牌置顶。
  Face-down and revealed cards remain draggable, retain position, and move to the front.
- 翻牌不重置位置，拖动不改变牌面。
  Revealing preserves position; dragging preserves the face.
- 默认双击空白桌面可展整副牌，包括移出屏幕的牌。
  Double-tapping empty space retrieves off-screen cards.
- 检查红蓝素材、全部 52 张牌、后台返回、系统重建及重复开始。
  Check both colors, all 52 cards, background/resume, recreation, and repeated sessions.
- 开盒后旋转手机或短暂切到后台并返回，检查牌面和位置。强制停止并重新打开后，应回到盒装状态，保留牌组颜色和花色映射。
  Check rotation and ordinary backgrounding. Force-stop the process and relaunch to verify a fresh deck and retained preferences.
- 在真机验证长时间操作、屏幕边缘、方向变化及断网体验。
  Verify sustained use, screen edges, orientation changes, and offline use on a phone.

自动检查运行方式见[开发说明](DEVELOPMENT.md)。
For automated checks, see [Development](DEVELOPMENT.md).

2.5.0 本地验证通过 16 项单元测试和 19 项设备测试。
Version 2.5.0 passed 16 unit tests and 19 device tests locally.
