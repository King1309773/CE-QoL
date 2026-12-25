# CE QoL 1.6.12 物品保护锁回归

本地构建并合并 JER。SHA-256 为 618BDC51ACAEDF5CF51309CFC0CBF3CDBE0F44AC6AEA0B5DE92F05616D6D5968。检查 1662 个中文键，指定两版 GraveStone 后 Gradle 测试 732 项全部通过，无跳过。

- LockBookTest 使用同一临时路径的两个独立实例，核对交错增加、重复锁定及解除，检查异常列表、无效条目和只读恢复时保留损坏原件。未启动两套游戏同时操作。
- v涛.5 隔离副本 profile-162-1612a 进入世界，模拟将锁定钻石镐拿在鼠标上，调用箱子界面的 Esc 与背包键处理，容器保持开启，物品仍在。限量为 1 的测试槽与 3 个苹果交换被拦截，单个苹果允许交换。
- 使用 RS TextFieldSearch 和原版 GuiTextField 核对聚焦、失焦、隐藏、切换界面后的快捷键判断。HEI 搜索栏仅核对父类调用。没有使用实体键盘或搜狗输入法实测。
- 原有丢弃、TrashSlot、重铸材料、RS 模拟仓库检查通过。未连接远程服务器。日志包含 LOCK_PASS、LOCK_1612_PASS、RS_LOCK_PASS、DROPS_SMOKE_COMPLETE。静音且未抓取鼠标，126.14 秒共 11550 次前台采样，桌面切换和光标范围变化均为零。
