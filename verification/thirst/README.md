# 技能补水实机验证

从项目根目录运行。夹具复用 `verification/drops/run-cleanroom.ps1` 的整包准备步骤，用静音设置启动 v涛.4 的隔离副本，然后创建一个临时单人世界。

```powershell
.\verification\thirst\run-cleanroom.ps1 -Artifact 'dist/ceqol-1.4.16.jar' -RunName 'skill-thirst-with-script'
.\verification\thirst\run-cleanroom.ps1 -Artifact 'dist/ceqol-1.4.16.jar' -RunName 'skill-thirst-without-script' -WithoutSkillScript
```

夹具检查面包在解锁前与解锁后的手持值、苹果的基础补水叠加、非食物和口渴条上限。随后在实际单人世界里进食，记录服务端水分。无脚本用例仅在隔离副本中移走脚本，检查角色仍可解锁同名技能时的基础预览和进食结果。正常通过时输出 `SKILL_THIRST_SMOKE_COMPLETE`。
