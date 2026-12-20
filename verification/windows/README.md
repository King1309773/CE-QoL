# Windows 后台游戏测试

统一使用 run-isolated.py 启动 build 下的测试副本。启动器优先创建具名非交互窗口站，若系统拒绝则使用 Windows 为本次登录分配的非交互窗口站。两种方式都要求新建独立桌面，关闭副本全屏并静音。仅在 WinSta0 上另建桌面仍可能影响前台鼠标。启动前由子进程核对窗口站和桌面名称，并确认窗口站标记为 interactive=False。核对不通过时终止，不回退到交互窗口站。不要直接运行测试用 java.args 或 launch-stock.json。

启动测试 JVM 时会用同目录的 javac 和副本已有的 ASM 库编译临时 FixtureCursorGuard。防护仅对该测试 JVM 有效。它拦截 LWJGL 的鼠标捕获、定位请求，以及 GLFW 光标模式和旧版 WindowsDisplay 的光标限制。需要真实鼠标捕获的手动测试不能用此方式验证。

每 100 毫秒检查输入桌面和鼠标可移动范围。无法确认隔离或范围出现变化时，启动器停止该次测试。其他应用主动限制鼠标或切换显示器也可能触发保护。启动器不会写入系统光标范围或移动鼠标。检查结果见副本的 desktop-probe.log，防护类加载信息见 stderr.log 或游戏日志中的 [fixture]。采样无法排除两次检查之间的瞬时变化。

## 无窗口回归

从仓库根目录运行 python -B verification/windows/test_isolated.py -v。环境变量 CE_JAVA8、CE_JAVA25 指向两个 JDK 的 java.exe，CE_ASM8、CE_ASM25 分别指向对应的 asm-debug-all-5.2.jar 和 asm-9.10.1.jar。测试用独立的 Java 类模拟输入库调用，不启动游戏或操作鼠标。
