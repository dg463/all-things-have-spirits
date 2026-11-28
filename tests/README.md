# Goety 仆从转换回归检查

## 执行

```powershell
.\tests\verify-goety.ps1 -JavaHome D:\JAVA
.\gradlew.bat build --offline
```

[验收脚本](<verify-goety.ps1>) 直接编译当前[生产兼容类](<../src/main/java/org/example/java/all_things_have_spirits/compat/GoetyServantCompat.java>)，不是复制算法。为避免增加发布依赖，Java API 替身内嵌于脚本，执行时生成到构建目录，不进入模组 jar。编译或断言失败会返回非零。

## 已验证范围

2026-11-23：16 项独立控制流回归通过；Forge 1.20.1-47.4.29 重混淆构建通过。

- 缺失仆从 ID 不查询默认值、不创建猪，保留原实体类型、UUID 和已写入的主人数据。
- 存在性检查被模拟成返回 true，但查到默认猪时，注册 ID 精确核对仍会拒绝。
- 空类型、空工厂结果、非 Mob 工厂结果、缺少原实体注册 ID 均不转换。
- 未安装 Goety、客户端、已是仆从、空参数均安全退出。
- 有效转换继承位置、朝向、动量、名称、装备和持久数据，血量按比例并限制范围。
- 加入世界时已具有封印主人、AI 和 Goety 主人；成功插入后才移除原实体。
- 插入失败返回 null，保留原实体；新旧装备不共享可变 ItemStack。

## 测试边界

这些是 **API 替身控制流回归，不是 Minecraft GameTest 或真实 Goety 整合包实测**。生产类仍由完整 Forge 构建检查 API 签名。已查阅本机 Forge 注册表实现：未知 ID 可以返回默认值，因此不能只检查 getValue 是否为 null。

源码与原有构建包在本次排查前已包含 containsKey 和注册名核对。本次保留这些防护，修正了装备复制与实体插入/移除顺序；不能据此认定用户运行环境已经加载该防护包。工作区 run/mods 未发现 Goety 包，无法验证用户游戏中的具体版本或是否重复加载。

## 游戏内确认

1. 完全退出游戏并备份存档，替换万物有灵旧包，确保同一实例中只保留一个版本，然后重新启动。
2. 安装适配的 Goety：创造模式用驯服印驯服没有仆从变种的生物，确认没有变猪、实体类型和 UUID 不变、主人正常。
3. 驯服具有实际注册仆从变种的生物，确认转换及主人关系；重复驯服不再次替换。
4. 另用未安装 Goety 的实例确认普通驯服仍可用。

已经由旧版本转成猪的实体不自动恢复；当前没有可靠的原实体类型还原记录。

# 阶段体继承与特殊坐骑回归（2026-11-23）

## 已通过

使用 Minecraft 1.20.1 / Forge 47.4.29 / 生于混沌 1.7.5 / GeckoLib 4.8.4 执行了 **7 组真实实体 GameTest**，全部通过：

1. 南瓜伯爵在实际血量阈值下拆分，恶魔马和无马伯爵继承主人；再次转换后的无头伯爵和头部也继承。同一主人故意不在线。
2. 连体骷髅实际拆分后的左右两只小骷髅均继承。
3. 真实来源主人优先于邻近其他主人的伯爵。
4. 嵌套来源正确恢复，无关嵌套、正常退出与异常清理后不泄漏。
5. 超距、错误类型、跨世界及已有主人保护。
6. 掠夺兽与四种恶魔马形态在原版物理中有实际位移，恶魔马地面起跳；输入减速、停止、下马、非主人控制权限检查通过。
7. 使用模拟 ServerPlayer 调用服务端右键与下马事件，五类坐骑空手免鞍上马、Shift下马、非主人拒绝通过。

[最新真实运行日志](<../build/compat-tests-log.txt>)、[最终包验收记录](<../build/compat-acceptance.json>)。

普通发布构建已重混淆；[发布验收脚本](<verify-release.py>) 确认包内包含必需 Mixin 和 refmap，且没有测试类、测试结构或打包的生于混沌／GeckoLib。此前16项Goety独立回归也已重跑通过。

## 复现

[开发配置](<compat.gradle>) 只在显式 `-PatsCompatTests` 时生效。[测试源码](<game/java/org/example/java/all_things_have_spirits/regression/CompatGameTests.java>)不进入正常发布构建。

先把合法取得的本地测试依赖复制到构建目录，命名为下面两项；这些包不是发布包的一部分：

```text
build/compat-libs/born-in-chaos-1.7.5.jar
build/compat-libs/geckolib-4.8.4.jar
```

```powershell
python tests/create-template.py
.\gradlew.bat runGameTestServer -PatsCompatTests --offline
.\tests\verify-goety.ps1
.\gradlew.bat build --offline
python tests/verify-release.py
```

## 准确的测试边界

- 阶段转换使用真实模组实体、注册表、原模组拆分过程与应用后的 Mixin，不是 API 替身。
- 移动物理使用测试专用 `Player.isLocalPlayer()` 驱动真实骑乘物理，**不是实际 LocalPlayer、键盘或客户端 GUI 测试**。
- 交互使用未加入追踪列表的模拟 ServerPlayer 与排队连接，**不是多人登录、网络同步测试**。
- 真实客户端键盘骑乘、多人车辆同步、未装生于混沌时的游戏启动，以及用户完整整合包兼容性尚未实测。
- 当前会话未提供 harness `verify` 工具；以上是工作区运行／发布验收，不冒称 harness 专用验收。
- 历史上已经失去主人数据的实体不自动恢复；需重新驯服。

# 使徒转换到觉醒使徒仆从（2026-11-23）

## 原因与修复

指定[测试实例](<F:/我的世界/versions/1/.minecraft/versions/原诡厄巫法唤魔生存>)安装 Goety 2.5.57.3 与 Goety Awaken 1.3.9.2。原代码只查询 `goety:apostle_servant`，但实际注册 ID 为 `goetyawaken:apostle_servant`。实例中万物有灵包的 SHA256 与上一轮发布包一致，不是旧包问题。

[兼容代码](<../src/main/java/org/example/java/all_things_have_spirits/compat/GoetyServantCompat.java>)新增精确映射 `goety:apostle` → `goetyawaken:apostle_servant`，并明确跳过已是使徒仆从的实体。其他转换规则及缺失注册、错误默认值、插入失败的保护保持不变。

## 验证

- 22 项生产源码独立回归通过，其中新增6项覆盖跨命名空间映射及失败保护。
- 使用指定实例的 Goety/Awaken/Curios 包，在隔离工作区运行8组 GameTest：此前7组加[使徒真实转换测试](<goety-game/java/org/example/java/all_things_have_spirits/regression/GoetyApostleGameTests.java>)，全部通过。
- 使徒测试从镇王印成功入口触发，确认最终类型、原生Goety主人UUID、本模组主人UUID、非敌对状态、无自然寿命、名称及血量比例；重复创造模式驯服不再次替换。
- 正式包构建及发布验收通过，不含测试类、测试结构或测试专用Mixin。

## 复现与测试边界

除此前生于混沌／GeckoLib测试依赖外，还需将合法取得的本地包放到以下构建路径；不会修改外部实例：

```text
build/compat-libs/goety-2.5.57.3.jar
build/compat-libs/goetyawaken-1.3.9.2.jar
build/compat-libs/curios-5.14.1.jar
```

```powershell
.\gradlew.bat runGameTestServer -PatsGoetyTests --offline
.\tests\verify-goety.ps1
.\gradlew.bat build --offline
python tests/verify-release.py --game-tests 23
```

Goety的 `IServant` 静态初始化在配置加载前读取值，会触发Forge的仅开发环境断言。[测试专用兼容钩子](<goety-game/java/org/example/java/all_things_have_spirits/regression/mixin/GoetyConfigParityMixin.java>)只让该初始化采用已核实的Forge正式环境默认值行为，不改变其它配置读取，且严格排除于正式包。测试使用隔离默认配置，不是用户完整整合包客户端运行；真实GUI及多人同步仍未实测。

已驯服但未转换的旧使徒不后台自动迁移；当前本人可用任一驯服印免费同步并触发已适配的仆从转换，详见下方“本人宠物免费同步”章节。

# 原生仆从收纳与双向友军保护（2026-11-24）

## 已实现

- [原生主人兼容](<../src/main/java/org/example/java/all_things_have_spirits/compat/GoetyOwnershipCompat.java>)只识别可确认的、非敌对玩家仆从；支持有循环／深度限制的主人链及已知离线玩家资料，不凭任意UUID认领NPC。
- [戒指](<../src/main/java/org/example/java/all_things_have_spirits/item/AllSoulsRingItem.java>)可收纳自己的原生仆从；保存完整NBT，保持原生主人、站立／游荡指令、寿命、装备与名称。放出只刷新原生客户端实体ID，不把主人改为持戒者，也不给原生仆从强加封印或额外跟随AI。
- 原生与封印归属冲突时保守拒绝；不自动重新认领无主、敌对或冲突实体。
- [友军事件](<../src/main/java/org/example/java/all_things_have_spirits/event/TamingContractSealEvents.java>)双向阻止友军索敌、伤害和强制还手；沿用不同玩家的合法宠物互为友军的规则。明确属于玩家的投射物不会退回错误的生物信用来源。
- 生物更新后清理旧友军目标／仇恨，坚守者同时处理Brain攻击目标；不关闭原生AI，不拦截普通敌怪战斗、玩家攻击或环境伤害。
- 原生仆从不再被附近封印生物的通用收养逻辑误写第二个主人。
- 收纳拒绝死亡或带乘客目标；解开的Leash不留在条目NBT。旧乘客树、死亡、缺失类型、无空间或插入失败的条目保持在戒指中，不生成副本或消耗记录。

## 已通过

- 无Goety模式：7组真实阶段体／坐骑GameTest通过，[日志](<../build/no-goety-test-log.txt>)。
- Goety模式：原有8组加[新增7组原生收纳与战斗回归](<goety-game/java/org/example/java/all_things_have_spirits/regression/GoetyRingAndFriendGameTests.java>)，共15组全部通过，[日志](<../build/servant-test-log.txt>)。
- 新增回归验证原生僵尸仆从及觉醒使徒仆从收纳／放出、戒指转交不改变主人、寿命和指令状态、权限／容量／乘客／死亡／失败保护、双向近战和投射物保护、野怪战斗、冲突／无主／敌对／NPC／环链／离线身份、旧仇恨及Brain清理、原版马和拴绳。
- 22项独立转换回归重跑通过。正式重混淆构建及[发布验收](<../build/compat-acceptance.json>)通过，不含测试类、测试专用Mixin或第三方包。

```powershell
.\gradlew.bat runGameTestServer -PatsCompatTests --offline
.\gradlew.bat runGameTestServer -PatsGoetyTests --offline
.\tests\verify-goety.ps1
.\gradlew.bat build --offline
python tests/verify-release.py --game-tests 23
```

## 准确的边界

测试使用真实Goety 2.5.57.3／觉醒1.3.9.2实体、NBT、Forge事件及应用后的Mixin；模拟ServerPlayer不执行真实登录握手。GameTestServer本来不带玩家资料缓存，测试装置只在该服务器安装本地GameProfileCache以验证离线身份，未修改正式服务器行为或进行网络认证。此前Goety早期配置默认值的测试专用兼容钩子仍严格排除于正式包。

完整整合包客户端GUI、轮盘渲染、实际多人网络同步和各种专有法术逐项实测尚未完成。友军保护适用于可追溯的生物攻击来源，不将无法归因的伤害或玩家主动攻击一概取消。没有修改外部整合包或存档。

# 本人宠物免费同步（2026-11-24）

用户已选择“不消耗”。[两种驯服印共用入口](<../src/main/java/org/example/java/all_things_have_spirits/item/TamingContractSealItem.java>)在普通前置检查之前确认本人身份，100%同步、不掷骰、不扣工具，跳过已驯服、血量与Boss限制；死亡、已移除、跨世界和无法确认归属的目标不获得豁免。

[同步权威判断](<../src/main/java/org/example/java/all_things_have_spirits/ai/seal/TamingOwnership.java>)使用有效原生主人优先级。原版宠物／马、标准OwnableEntity及已核验Goety接口受支持，不猜测其它模组的私有NBT或setter。真实原生主人可主动修复冲突的旧封印标签；旧标签的另一玩家不能借此夺取宠物。原生无主但已有可信本人封印的目标，可通过显式同步补齐原生主人。

- Goety原生仆从不重复转换，已有主人链不无故扁平化，寿命与站立／游荡指令保留。已适配使徒仍可从本人已封印状态转换到觉醒使徒仆从。
- 同步不重复安装Goal、不重复调用已满足的原版驯服setter，不反复给宠物回血，也不重新认领附近实体。
- 原生仆从读档／同步时保留原生AI；仅清理本模组旧注入Goal，不追加会抢指令的跟随行为。
- 其他已有主人的目标在生存模式不允许抢宠；野生目标仍保留普通前置、成功率和每次消耗。创造模式保留明确改主能力。

## 已通过

- [无Goety运行日志](<../build/owned-sync-no-goety-log.txt>)：原有7组加[通用同步3组](<game/java/org/example/java/all_things_have_spirits/regression/OwnedTamingGameTests.java>)，共10组通过。
- [Goety运行日志](<../build/owned-sync-goety-log.txt>)：原有15组加通用3组及[原生同步5组](<goety-game/java/org/example/java/all_things_have_spirits/regression/NativeOwnedSyncGameTests.java>)，共23组通过。
- 本人满血宠物、本人Boss、部分驯服标志、原生／封印冲突、父体链、未知／循环归属、普通野生消耗、创造模式改主和使徒转换均有回归覆盖；22项独立转换检查也已通过。
- 正式重混淆与[发布验收记录](<../build/compat-acceptance.json>)通过；源码测试及测试专用依赖不在发布包中。

该轮源码的 `-PatsCompatTests` 运行10组，`-PatsGoetyTests` 运行23组，发布检查使用 `python tests/verify-release.py --game-tests 23`。标准Ownable接口的通用边界用测试Pig子类覆盖，不冒称实际外部模组实测；原版和Goety测试使用真实实体及应用后的Mixin。测试玩家与资料缓存仍为隔离装置，完整整合包GUI和真实多人网络尚未实测。

# 归藏戒：Goety 仆从与驯服生物完整收纳（2026-11-25）

## 修复

[归藏戒](<../src/main/java/org/example/java/all_things_have_spirits/item/AllSoulsRingItem.java>)沿用原生 `IOwned`、`IServant` 及标准驯服接口的本人归属判定；无需重新使用驯服印。未安装 Goety 时没有强制依赖，不改变原版宠物行为。原生主人／封印冲突、未知或循环主人链、无主及敌对生物不会被错误认领。

核对 Goety 2.5.57.3 实际字节码后，修复三项原生副作用：

1. `Owned.remove(DISCARDED)` 在 `hasSummons()` 时会改写世界中子仆从的主人。收纳原生生物改用 `UNLOADED_TO_CHUNK` 非销毁理由，仍执行正常停止追踪、停止 tick 和释放 UUID 的回调，但不触发消失／死亡时的子仆从改主。
2. 原生 `saveOwnedData` 省略 `isHostile=false`；读档时缺字段会重新按 `Enemy` 类型推断敌对状态。[兼容层](<../src/main/java/org/example/java/all_things_have_spirits/compat/GoetyOwnershipCompat.java>)在收纳快照补存实际布尔值，不改主人、不在放出时一律强制非敌对。
3. 黑狼的原生 `setUpgraded` 在读档期间自动回满血；放出时在全部原生读档钩子之后恢复记录中的血量，保留戒内正常恢复的结果。

物品数据格式、容量和网络协议不变；原生生物不强加封印或额外 AI。旧条目仍可读取，但不猜测以前未保存的敌对状态，也不后台修复已经被旧逻辑改写的归属链。中英文提示更新为直接收纳自己的宠物或仆从。

## 已通过

- 无 Goety：**12组真实 GameTest** 全部通过，[日志](<../build/ring-no-goety-verified.log>)。
- Goety 2.5.57.3／觉醒1.3.9.2：**31组真实 GameTest** 全部通过，[日志](<../build/compat-tests-log.txt>)。
- [本次测试类](<goety-game/java/org/example/java/all_things_have_spirits/regression/GoetyOwnedCreatureRingGameTests.java>)新增4组：黑狼完整 NBT 与年龄／坐姿／升级／寿命／名称／血量；真实攻击事件入口本人收纳、他人拒绝并取消攻击；死灵法师与僵尸子仆从归属链；已驯服 `Damned` 的非敌对状态放出后保持。
- 重跑原有僵尸仆从、觉醒使徒、非 `IServant` 吸血蝙蝠、标准 `OwnableEntity`、主人冲突、容量、乘客及插入失败保护。独立转换回归22项通过。
- 正式重混淆构建与[发布验收](<verify-release.py>)通过，[验收记录](<../build/compat-acceptance.json>)；包内不含测试类、测试结构、测试专用 Mixin 或第三方模组。

```powershell
$env:JAVA_HOME='D:\JAVA'
.\gradlew.bat runGameTestServer -PatsCompatTests --offline
.\gradlew.bat runGameTestServer -PatsGoetyTests --offline
.\tests\verify-goety.ps1 -JavaHome D:\JAVA
# 只清理编译/资源输出，保留 build 下的本地测试依赖和运行日志。
.\gradlew.bat cleanCompileJava cleanProcessResources build --offline
python tests/verify-release.py --game-tests 31
```

## 测试边界

真实实体、原生 NBT 与已应用 Mixin 已验证；测试玩家是模拟连接的 `ServerPlayer`，必要时加入实体世界供 Goety UUID 查询，但没有真实登录握手或多人网络。未实测完整整合包客户端、轮盘渲染或所有特殊仆从法术。黑狼原生 `isBaby()` 恒为 false；测试检查其实际保存的年龄，不把负年龄误认为会显示幼年形态。隔离环境缺少觉醒的其它可选联动模组时，会出现相关配方／标签错误，不影响本次31项所需测试全部通过。未修改任何外部实例或存档。

# 奥术方匣对照：左键入口与收纳权限（2026-11-25）

用户实测：同一整合包里所有诡厄巫法及附属生物用归藏戒左键**毫无反应**，而奥术方匣可以收。已核对实例内 `all_things_have_spirits` 与 `goety` 两个包的 SHA256 均与工作区交付包／测试依赖一致，排除旧包与版本不符。

## 方匣做法与差异

`com.Polarice3.Goety.common.items.magic.EsotericTesseract#onLeftClickEntity` 的条件是：目标是 `Mob`、存活、实现 `OwnableEntity`、`getOwner() == 玩家`、`canChangeDimensions()`，**完全不检查 `isHostile`**；收纳成功返回 `true` 取消攻击并 `discard()`。

归藏戒原来的两处不同：

1. 收纳只挂在 `AttackEntityEvent` 上，没有物品左键钩子；
2. `capture` 的 Goety 分支要求 `isFriendlyOwnedMob`/`isOwnedMobBy`，二者都经过 `hasNonHostileOwnedOwner`，即 **`isHostile` 必须为 false**；不满足时 `return false`，**既不提示也不拦截**，所以表现为「左键没反应」。

Goety `Owned.defineSynchedData` 里 `HOSTILE` 默认是 `false`，构造器还会 `checkHostility()`，因此敌对门禁不能解释“全部生物”，不把它当作唯一根因；本轮同时加入一次性诊断日志，供整合包下一轮直接定位。

## 修改

- [归藏戒](<../src/main/java/org/example/java/all_things_have_spirits/item/AllSoulsRingItem.java>)新增 `onLeftClickEntity`（与方匣同一物品钩子，客户端不写 NBT），[事件类](<../src/main/java/org/example/java/all_things_have_spirits/event/AllSoulsRingEvents.java>)删除 `onAttack`，收纳只剩一个入口。
- [归属兼容层](<../src/main/java/org/example/java/all_things_have_spirits/compat/GoetyOwnershipCompat.java>)新增 `isRingOwner`（直接主人 UUID／`getTrueOwner()`／有效主人链，均不看 `isHostile`）与 `hasConfirmableOwner`；他人的生物、封印冲突、循环或无法确认的主人链仍拒绝。无主野怪照常可攻击。
- 收纳成功仍不改写原生主人与 `isHostile`，保留非销毁式暂存、显式 `isHostile` 快照、原生读档后恢复血量；物品 NBT、容量、右键放出与网络协议不变。
- 新增去重日志：每次原生收纳被拒输出一次「原因＋实体类型＋ownerId＋trueOwner＋hostile＋封印主人」，每会话最多20条；Goety 已安装但归属接口解析失败时警告一次。

## 已通过

- 无 Goety：**13组**真实 GameTest 通过（新增1组：原版驯服狼经物品左键钩子收纳）。
- Goety 2.5.57.3／觉醒1.3.9.2：**35组**真实 GameTest 通过，日志 `build/compat-tests-log.txt`。
- 新增4组关键回归：同一条件下真实 `goety:esoteric_tesseract` 与归藏戒对僵尸仆从／黑狼／觉醒使徒都判定为已处理；`isHostile=true` 的本人仆从经 `Player.attack` 可收且放出后标志不变；他人 `Player.attack` 不收纳、不伤害；`ServerboundInteractPacket.createAttackPacket` → `handleInteract` 数据包路径可收。原攻击入口测试改为真实 `Player.attack`，不再直接调用事件。
- 独立转换回归22项通过；正式重混淆构建与[发布验收](<verify-release.py>)通过，`jarSha256=6ce42721…`，包内不含测试类、测试结构或测试专用 Mixin。

```powershell
$env:JAVA_HOME='D:\JAVA'
.\gradlew.bat runGameTestServer -PatsCompatTests --offline     # 13
.\gradlew.bat runGameTestServer -PatsGoetyTests --offline      # 35（发布验收读取最后一次运行日志）
.\tests\verify-goety.ps1 -JavaHome D:\JAVA                     # 22
.\gradlew.bat cleanCompileJava cleanProcessResources build --offline
python tests\verify-release.py --game-tests 35
```

## 测试边界

方匣对照用的是真实物品与真实 `onLeftClickEntity`，但玩家仍是模拟连接的 `ServerPlayer`；没有真实客户端点击、GUI 或多人网络。数据包测试使用内存中的 `ServerGamePacketListenerImpl`，不经过真实 socket。未在用户整合包内复测，日志用于确认实际拒绝分支；若仍无效，请提供 `latest.log` 中 `Ring capture rejected` 行。

# 驯养革新（Domestication Innovation）项圈标签兼容（2026-11-25）

## 已通过

- 无 DI：`gradlew runGameTestServer -PatsCompatTests --offline` → **14** 组（原 13 + 新增[封印主人桥](game/java/org/example/java/all_things_have_spirits/regression/DomesticationCompatGameTests.java) 1 组）。
- DI 1.7.1 + Citadel 2.6.3：`gradlew runGameTestServer -PatsDiTests --offline` → **20** 组全过（14 + 6 组[项圈标签回归](di-game/java/org/example/java/all_things_have_spirits/regression/DomesticationInnovationGameTests.java)）。
- Goety 回归：`gradlew runGameTestServer -PatsGoetyTests --offline` → **36** 组全过（原 35 + 封印主人桥 1 组）。
- 发布验收：`python tests/verify-release.py --game-tests 20` → PASS；jar 含新 Mixin / 兼容类，不含 DI、Citadel、测试类与测试结构。

DI 6 组覆盖：主人贴项圈标签（`health_boost` 写入、`HasPetCollar`、标签消耗、重复贴标签替换附魔）、他人右键被拒且不消耗、未封印生物不被当作宠物、`poison_resistance` 附魔真实 tick 解毒、Deed of Ownership 转移封印主人、原版驯服狼仍被 DI 原生识别且封印桥不误判。

## 复现

把合法取得的本地测试包放到 `build/compat-libs`（不提交、不打进发布包）：

```text
build/compat-libs/domesticationinnovation-1.7.1.jar
build/compat-libs/citadel-2.6.3.jar
```

```powershell
$env:JAVA_HOME='D:\JAVA'
.\gradlew.bat runGameTestServer -PatsCompatTests --offline   # 14
.\gradlew.bat runGameTestServer -PatsDiTests --offline        # 20（最后一次运行日志用于发布验收）
.\gradlew.bat runGameTestServer -PatsGoetyTests --offline     # 36
.\gradlew.bat cleanCompileJava cleanProcessResources build --offline
python tests\verify-release.py --game-tests 20
```

## 测试边界

- 这些是**真实 DI 模组实体、事件、注册表与真实 Mixin 注入**的 GameTest，不是 API 替身；但玩家是**未加入关卡的 ServerPlayer / mock Player**（DI 的 Deed 分支会给玩家发包，裸 ServerPlayer 没有 connection 会 NPE），不是真实登录、没有网络同步。
- 未在真实客户端验证项圈标签的粒子/音效/渲染；DI 本身不给所有生物渲染可见项圈，标签本质是宠物附魔 + `HasPetCollar` 标记。
- 未逐项验证 DI 全部 30+ 种宠物附魔，只抽样 `health_boost` 数据与 `poison_resistance` tick。
- 只测了 DI 1.7.1 + Citadel 2.6.3；其它版本靠 `@Pseudo` + `require = 0` 静默降级，启动自检会在方法缺失时打 WARN。
- 未在用户完整整合包中启动验证。

# Alex's Mobs 虚空蠕虫肢节同步（2026-11-25）

## 已通过

- 无 Alex's Mobs：`gradlew runGameTestServer -PatsCompatTests --offline` → **16** 组（原 14 + 新增[封印读写安全网](game/java/org/example/java/all_things_have_spirits/regression/VoidWormSegmentSafetyGameTests.java) 2 组）。
- Alex's Mobs 1.22.9 + Citadel 2.6.3：`gradlew runGameTestServer -PatsAlexsMobsTests --offline` → **21** 组全过（16 + 5 组[虚空蠕虫肢节回归](alexsmobs-game/java/org/example/java/all_things_have_spirits/regression/VoidWormSegmentGameTests.java)）。
- DI 回归：`-PatsDiTests` → **22** 组全过；Goety 回归：`-PatsGoetyTests` → **38** 组全过。
- 发布验收：`python tests/verify-release.py --game-tests 21` → PASS；jar 含 `VoidWormSegments`（`alexsmobs`/`void_worm_part`/`getChildId`/`getSplitFromUUID` 标记）与 `SealedMobData` 的非 Mob 写入路径，不含 Alex's Mobs、Citadel、测试类与测试结构。

Alex's Mobs 5 组覆盖：驯服后整条肢节链（≥5 节）全部带主人标签与 `ats_sealed`；砍死中间肢节后原模组分裂出的新虫已封印且主人相同、其剩余肢节也带标签；野生虫分裂后两条都未被误封；先驯服后重建肢节时新肢节自动继承；已封印肢节被当作友军（`isTamedMob` 为真、`isFriendly` 成立）。无模组 2 组覆盖：非 Mob 的 `LivingEntity`（盔甲架）默认不封印、肢节助手完全空转不写数据，`writeOwnerTag` 能正常给非 Mob 写标签，普通 Mob 封印行为不变。

## 复现

把合法取得的本地测试包放到 `build/compat-libs`（不提交、不打进发布包）：

```text
build/compat-libs/alexsmobs-1.22.9.jar
build/compat-libs/citadel-2.6.3.jar
```

```powershell
$env:JAVA_HOME='D:\JAVA'
.\gradlew.bat runGameTestServer -PatsCompatTests --offline     # 16
.\gradlew.bat runGameTestServer -PatsAlexsMobsTests --offline  # 21（最后一次运行日志用于发布验收）
.\gradlew.bat runGameTestServer -PatsDiTests --offline         # 22
.\gradlew.bat runGameTestServer -PatsGoetyTests --offline      # 38
.\gradlew.bat cleanCompileJava cleanProcessResources build --offline
python tests\verify-release.py --game-tests 21
```

## 测试边界

- 用的是**真实 Alex's Mobs 1.22.9 实体与真实分裂逻辑**（`EntityVoidWormPart#die`），不是替身；玩家是 mock Player（创造模式），没有真实登录与网络同步。
- 肢节致死用 `hurt(generic, 1000)` 直接打到 0 血，等价于「砍断」但不等价于真人挥剑的每一帧伤害计算；未验证穿传送门、跨维度、区块卸载边界下的肢节链重建。
- 只测了 Alex's Mobs 1.22.9；反射方法改名时 helper 静默降级（不再同步肢节，但不会崩），这 5 组测试会立刻暴露。
- GameTest 结构在同一世界里并行运行，因此「找分裂虫」按原模组契约反查（新虫的 `childId` 等于被接管肢节的 UUID），不按距离扫描；`CompatGameTests#findChild` 也改为只统计已继承本组主人 UUID 的子体，避免相邻结构召唤的同类实体干扰。

# 配置文件：驯服名单 / 生命与成功率 / 全模组数值（2026-11-25）

## 修改

[Config](<../src/main/java/org/example/java/all_things_have_spirits/Config.java>) 从 4 个配置项扩到 55 个，全部按 `[taming]` / `[taming.contract]` / `[taming.royal]` / `[seal]` / `[summon]` / `[voidWorm]` / `[items]` / `[facilities]` 分组；三个旧键（`domesticationInnovationCompat`、`pinkBeaconPetRecall`、`pinkBeaconPetRecallRadius`）保持根级路径不变。所有值都写进 `public static` 快照字段，`ModConfigEvent`（Loading + Reloading）统一刷新，支持热重载；加载后打一条自检日志（名单模式/条数、两张印的概率与生命规则摘要），配置读取失败则回退默认值。删掉了 Gradle 模板遗留的 `logDirtBlock`/`magicNumber`/`magicNumberIntroduction`/`items` 及其打印代码。

新增 [TamingRules](<../src/main/java/org/example/java/all_things_have_spirits/ai/seal/TamingRules.java>)：黑/白名单判定，支持 `modid:*` 通配，不缓存（每次按需解析，热重载与测试都不会有失效问题）。名单只拦「新驯服」，本人宠物同步永远放行；同时作用于召唤物继承（`SummonOwnerLinker`）与虚空蠕虫分裂体认领（`VoidWormSegments`）。

[SealPolicy](<../src/main/java/org/example/java/all_things_have_spirits/ai/seal/SealPolicy.java>) 改为每次调用读配置：成功率、boss 成功率、是否允许 boss、三条生命规则（低于玩家 / 低于最大生命值百分比 / 低于固定生命值，boss 有独立百分比），规则之间是「或」，三条全关 = 不做生命限制。印的工具提示改为按配置动态生成（新增 `tooltip.all_things_have_spirits.taming.*` 中英文案），不再硬编码「50%」。

其余数值接线（读时取值，无新 API）：护主/索敌/跟随/传送/速度、坚守者怒气、女巫支援、召唤物继承半径与记忆时长、虚空蠕虫肢节半径、藏戒容量、归咫尺绑定数、梳子、飞盘、宠物床、喂食器、饲料盆。

## 已通过

- 无第三方模组：`gradlew runGameTestServer -PatsCompatTests --offline` → **28** 组（原 16 + 新增[配置回归 12 组](game/java/org/example/java/all_things_have_spirits/regression/TamingConfigGameTests.java)）。
- Alex's Mobs 1.22.9 + Citadel 2.6.3：`-PatsAlexsMobsTests` → **34** 组全过（28 + 5 组肢节回归 + 1 组「被拉黑的虫不驯服也不认领分裂体」）。
- DI 1.7.1 + Citadel：`-PatsDiTests` → **34** 组全过；Goety 2.5.57.3／觉醒：`-PatsGoetyTests` → **50** 组全过。
- 发布验收：`python tests/verify-release.py --game-tests 34` → PASS；jar 含 `TamingRules`、`SealPolicy#isBossWeakEnough` 与全部配置键字符串，模板配置键已消失，不含测试类与第三方模组。

12 组配置回归覆盖：默认值自检（模式=黑名单、概率 0.5/1.0、boss 0.0/0.75、生命规则）、黑名单拦下指定实体且不消耗印、`minecraft:*` 通配与跨命名空间不误伤、白名单只放行名单内（空白名单全拦）、`listIgnoresCreative` 绕过、关闭全部生命规则后满血可驯服、`maxHealthFraction` 生效、`maxHealthAbsolute` 生效、概率 0 必失败 / 概率 1 必成功、`consumeOnSuccess`/`consumeOnFailure` 各自生效、boss 门禁（关→拒、开→成功、镇王印 `allowBoss=false` 也拒）、名单同时作用于 `SummonOwnerLinker.tryAdopt`。

## 复现

```powershell
$env:JAVA_HOME='D:\JAVA'
.\gradlew.bat runGameTestServer -PatsCompatTests --offline     # 28
.\gradlew.bat runGameTestServer -PatsAlexsMobsTests --offline  # 34（最后一次运行日志用于发布验收）
.\gradlew.bat runGameTestServer -PatsDiTests --offline         # 34
.\gradlew.bat runGameTestServer -PatsGoetyTests --offline      # 50
.\gradlew.bat cleanCompileJava cleanProcessResources build --offline
python tests\verify-release.py --game-tests 34
```

## 测试边界

- 配置回归直接改 `Config` 的运行时快照字段（游戏逻辑只读它们），并在 `finally` 里 `Config.resetToDefaults()` 复原；没有真的去写 TOML 文件再重启。**热重载路径（`ModConfigEvent.Reloading`）只验证了「同一套刷新代码」，没有在测试里真的改文件后 `/reload`**。
- 生成的 TOML 结构与分组已用实际运行产物核对（`build/compat-run/config/all_things_have_spirits-common.toml`，8 个分组 + 3 个根级键）。
- 未验证真实客户端工具提示渲染（只验证组件生成逻辑与服务端启动不报错），未验证多人环境下客户端与服务端配置文件不一致的场景（`allSoulsRingCapacity` 这类 GUI/校验共用的键已在文档标注）。
- 数值改动后的实际手感（跟随速度、护主距离等）未逐项实测，只保证接线正确、默认值行为与改前一致。


# 宠物击杀与「怪物猎人」成就归属（2026-11-26）

## 原因与修复

原版只有 `LivingEntity#die` 里的 `getKillCredit()`（最近造成伤害的玩家 `lastHurtByPlayer`）会调用 `ServerPlayer#awardKillScore`，进而触发 `CriteriaTriggers.PLAYER_KILLED_ENTITY`（`KilledTrigger`）。被驯服生物单独击杀时，伤害来源实体是宠物，`lastHurtByPlayer` 为空，玩家没有任何击杀信用，所以 `minecraft:adventure/kill_a_mob`（怪物猎人）与 `kill_all_mobs`（怪物猎人·全部）的判据永远不触发。

现由 [PetKillCreditEvents](<../src/main/java/org/example/java/all_things_have_spirits/event/PetKillCreditEvents.java>) 在 `LivingDeathEvent`（`LOWEST`；死亡被其它模组取消时跳过）里补发同一判据，主人解析由 [PetOwnership](<../src/main/java/org/example/java/all_things_have_spirits/ai/seal/PetOwnership.java>) 完成：原生 Goety 实体以 Goety 归属为唯一权威（只认友好且能解析到具体玩家的主人；敌对标志的仆从/原生生物不记。第一次 Goety 套件运行暴露过这一点：Goety 自己的 `ServantEvents` 也会给敌对仆从的主人触发击杀判据，所以负向断言放在本模组的归属解析层，而不是端到端成就），其余实体按原版 `TamableAnimal` / `AbstractHorse` / `OwnableEntity` &gt; 驯契印 NBT 解析；非 `Mob` 的封印实体（虚空蠕虫肢节）也覆盖。**只补成就**：统计、计分板、经验、掉落（`killed_by_player`）均不变；原版在主人最近打过目标时会自行记一次信用，补统计会双倍，给宠物农场开玩家击杀掉落也超出本次报障。主人离线、宠物击杀玩家不补；同一击杀多只宠物补刀不会重复发奖。

## 新增回归

- base 4 条 [PetKillCreditGameTests](<game/java/org/example/java/all_things_have_spirits/regression/PetKillCreditGameTests.java>)：封印狼近战击杀记给主人、原版驯服狼同理、封印骷髅箭矢击杀按发射者记给主人、野生狼 / 主人不在线的封印生物不记且不抛异常。
- Goety 2 条 [GoetyKillCreditGameTests](<goety-game/java/org/example/java/all_things_have_spirits/regression/GoetyKillCreditGameTests.java>)：原生友好仆从击杀端到端完成主人成就；敌对原生仆从在 `PetOwnership` 归属层解析为「没有主人」（Goety 自带的 `ServantEvents` 也会触发击杀判据，属 Goety 行为，不在本模组的负向断言范围）。
- 发布验收新增断言：`event/PetKillCreditEvents.class` 含 `KilledTrigger` 与 SRG 字段 `f_10568_`（即 `PLAYER_KILLED_ENTITY`，重混淆后不再保留官方名），`ai/seal/PetOwnership.class` 含 `playerOwner`/`getOwnerUUID`，防止修复被后续重构悄悄移除。

## 命令与通过标准

```powershell
.\gradlew.bat runGameTestServer -PatsCompatTests --offline   # 32 条 base GameTest
.\gradlew.bat runGameTestServer -PatsGoetyTests --offline     # 32 + 24 = 56 条（含 Goety 套件）
.\tests\verify-goety.ps1
.\gradlew.bat build --offline
python tests/verify-release.py --game-tests 32
```

`verify-release.py` 读取 `build/compat-run/logs/latest.log`，所以跑完 Goety 套件后必须重跑 base 命令再 build/verify。

## 准确的测试边界

- 成就断言使用 `ServerPlayer#getAdvancements()` 的真实 `PlayerAdvancements`（`ServerPlayer` 构造函数创建）；玩家由 `GenericOwnedRingGameTests.actor` / `GoetyRingAndFriendGameTests.actor` 创建并加入实体表，不是真实登录客户端，未做真实客户端成就弹窗、多人同步与断线重连测试。
- 只断言原版「怪物猎人」判据（`kill_a_mob`）；`kill_all_mobs` 等其它 `player_killed_entity` 成就共用同一触发器，未逐条断言。
- 未验证第三方私有数据宠物（不实现 `OwnableEntity`）的主人，以及宠物农场对玩家击杀掉落的实际影响（本修复刻意不改掉落）。

# 猪灵 / 猪灵蛮兵 Brain 索敌（2026-11-27）

## 原因与修复

1.20.1 的 `Piglin` / `PiglinBrute` 没有 `registerGoals`，攻击由 Brain 的 FIGHT activity 执行：`MeleeAttack` / `CrossbowAttack` 从 `MemoryModuleType.ATTACK_TARGET` 取目标，**不读 `Mob#target` 字段**。旧实现只调用 `SealedWardenTargeting.apply -> mob.setTarget`，所以目标选择 Goal 显示已有目标，Brain 却完全不知道，驯服后站着不打。

只写 `ATTACK_TARGET` 仍不够：它们的 FIGHT activity 第一个行为是 `StopAttackingIfTargetInvalid.create((piglin, target) -> !isNearestValidAttackTarget(piglin, target))`，目标不在 `findNearestValidAttackTarget` 的“最近合法目标”里就会被每 tick 清掉。该查找优先读取 `MemoryModuleType.ANGRY_AT`（UUID），因此桥接必须同时写 `ATTACK_TARGET` 与 `ANGRY_AT`，再激活 `Activity.FIGHT`。

修复由 [SealedBrainTargeting](<../src/main/java/org/example/java/all_things_have_spirits/ai/seal/SealedBrainTargeting.java>) 负责；三个目标 Goal（主动索敌 / 护主 / 协战）在 `tick()` 里于 Brain tick 之前同步，在 `stop()` 里清理。同步点选 Goal tick 的依据是 `Mob#serverAiStep` 先 tick 目标选择器、再调用 `customServerAiStep()`（其中才 tick Brain），因此不需要新增 Mixin。坚守者仍走原来的怒气 + `ATTACK_TARGET` 路径，未改动。

## 新增回归

- base 4 条 [SealedBrainTargetingGameTests](<game/java/org/example/java/all_things_have_spirits/regression/SealedBrainTargetingGameTests.java>)：封印猪灵击杀敌人并断言 `ATTACK_TARGET`/`ANGRY_AT`、封印猪灵蛮兵同理、只有主人时不会锁定主人也不会扣血、目标死亡后 `ATTACK_TARGET`/`ANGRY_AT` 被清空。
- 发布验收新增断言：`ai/seal/SealedBrainTargeting.class` 含 `isBrainDriven`/`sync`，且 `SealedAttackHostileGoal.class` 引用 `SealedBrainTargeting`，防止桥接被后续重构移除。

## 命令与通过标准

```powershell
.\gradlew.bat runGameTestServer -PatsCompatTests --offline   # 36 条 base GameTest
.\gradlew.bat runGameTestServer -PatsGoetyTests --offline     # 36 + 24 = 60 条（含 Goety 套件）
.\gradlew.bat build --offline
python tests/verify-release.py --game-tests 36
```

## 测试边界

- 用 `GenericOwnedRingGameTests.actor` 创建真实 `ServerPlayer` 并加入实体表，不是真实登录客户端；只验证服务端 Brain 记忆与实际伤害，未验证客户端动画/音效。
- 只覆盖近战 FIGHT；持弩猪灵复用同一 `ATTACK_TARGET`，未单独写远程测试。
- 猪灵附近 8 格内存在僵尸猪灵时，原版 `isNearZombified` 仍会让它放弃当前目标，属于原版回避逻辑，本轮不绕过。
- `Hoglin` / `Zoglin` 未包含在本轮修复内，仍保留“brain 决定攻击、可能不服从 setTarget”的原有限制。









# 三件指南（2026-11-27）

新增 `AnimalFriendshipGameTests`（6 条）、`EnvironmentalGuideGameTests`（6 条）、`PeaceGuideGameTests`（3 条），base 套件 36 → 51。

- 动物和平：`LivingAttackEvent` / `LivingHurtEvent` 双向取消，`LivingChangeTargetEvent` 拒绝动物锁定携带者，`TickEvent.LevelTickEvent` 每 10 tick 清理 Brain `ATTACK_TARGET`。测试覆盖近战、箭、狼索敌、疣猪兽 Brain 目标清理，以及「只有携带者受保护」的对照。
- 环境保护：`EntityMobGriefingEvent` → `DENY`（苦力怕/凋零头颅走 `Level#explode` 的 MOB 分支），`ExplosionEvent.Detonate` → `clearToBlow()` 兜底，不取消爆炸本体。测试覆盖封印苦力怕/凋零头颅不破方块、爆炸仍伤实体、`EntityMobGriefingEvent` 只对携带指南主人的宠物 DENY、未驯服苦力怕照常破坏。
- 和平共处：同时覆盖两条效果 + 配方存在性（两件指南无序合成）。
- 注意：`ServerPlayer` 出生自带 60 tick 无敌，涉及玩家受伤的用例要延迟 70 tick 再断言。

命令与计数：

- `gradlew.bat runGameTestServer -PatsCompatTests --offline` → 51
- `gradlew.bat runGameTestServer -PatsGoetyTests --offline` → 75


# 驯服状态继承（2026-11-27）

新增 `ConversionInheritanceGameTests`（5 条），base 套件 51 → 56。

- 实现：`MobConvertToMixin` 在 `Mob#convertTo` 的 RETURN 处回调 `ConversionInheritance.inherit`。村民感染走的就是 `convertTo`，而它不发 Forge `LivingConversionEvent`，所以必须挂方法本体。
- 继承内容：`SealedMobData.copyOwner`（主人标签 + 不消失 + 血条 + 驯服补丁）+ `SealedMobGoals.install`（护主 / 协战 / 跟随）。
- 用例：封印僵尸咬死村民 → 僵尸村民带同一主人；野僵尸对照不继承；僵尸 → 溺尸继承；僵尸村民 → 村民治愈继承；`inheritOwnerOnConversion=false` 时不继承。
- 注意：感染用例要把难度设成 `HARD`（普通难度是 50% 随机），并通过 `villager.setLastHurtByMob(zombie)` + `zombie.killedEntity(...)` 复现真实击杀路径。

命令与计数：

- `gradlew.bat runGameTestServer -PatsCompatTests --offline` → 56
- `gradlew.bat runGameTestServer -PatsGoetyTests --offline` → 80

# OwnableEntity 抽象方法补全（2026-11-27）

## 原因与修复

第三方模组（如神秘遗物扩展 Enigmatic Addons）会对任意 `Mob` 执行 `entity instanceof OwnableEntity`，
再直接调用 `((OwnableEntity) entity).level()` 去查实体。`MobOwnableEntityMixin` 让所有 `Mob` 都实现
`OwnableEntity`，但 1.20.1 里该接口有两个抽象方法 `getOwnerUUID()` 与 `EntityGetter level()`；原版
`Entity#level()` 返回的是 `Level`，而接口是 Mixin 后加进 `Mob` 的，javac 从没生成过返回 `EntityGetter`
的协变桥，JVM 在类层级里找不到这个描述符的实现，就在 Tick 时抛
`AbstractMethodError: ... does not define or inherit ... 'EntityGetter level()'`（`m_9236_`）导致崩服。

修复：[MobOwnableEntityMixin](<../src/main/java/org/example/java/all_things_have_spirits/mixin/MobOwnableEntityMixin.java>)
自己补上 `public EntityGetter level()`，与已有的 `getOwnerUUID()` / `getOwner()` 一起覆盖接口全部方法。

## 新增回归

- base 套件新增 2 条 [OwnableEntityBridgeGameTests](game/java/org/example/java/all_things_have_spirits/regression/OwnableEntityBridgeGameTests.java)：
  普通猪经 Mixin 实现 `OwnableEntity` 后 `level()` / `getOwner()` / `getOwnerUUID()` 全部可解析；
  已驯契僵尸的 `level()` 与 `getOwner()` 返回正确的主人对象。
- 反向验证：临时移除 `level()` 桥后本套件正好 2 条失败，报出与崩溃报告同源的
  `... does not define or inherit ... 'EntityGetter level()' ...`。
- 发布验收新增断言：`MobOwnableEntityMixin.class` 含 `m_9236_` 与 `net/minecraft/world/level/EntityGetter`。

命令与计数：

- `gradlew.bat runGameTestServer -PatsCompatTests --offline` → 58（原 56 + 2）
- `python tests/verify-release.py --game-tests 58`

# 驯服动态概率 + 无目标回血 + 准心概率 HUD（2026-11-27）

## 内容

- **无目标回血**：接上了原本已存在但未实现的 `[seal.regen]` 配置。[SealedRegenEvents](<../src/main/java/org/example/java/all_things_have_spirits/event/SealedRegenEvents.java>) 监听 `LivingEvent.LivingTickEvent`，已驯服/有主生物（`SealedMobData.isTamedMob`）在**没有敌对目标**（`getTarget()` 为空或已死）时，每 `intervalTicks`（默认 20 = 1 秒）恢复 `amount`（默认 1 点）血；满血、有目标、非驯服生物都不回。
- **动态捕获概率**：[SealPolicy.dynamicChance](<../src/main/java/org/example/java/all_things_have_spirits/ai/seal/SealPolicy.java>) 替代固定概率。
  - 血量因子 = 1 − 目标当前血量 / 目标最大血量（越低越高）；接近度因子 = 1 − |玩家生命上限 − 目标最大血量| / 两者较大值（越接近越高）。
  - 权重默认血量 0.7 / 接近度 0.3（`[taming.dynamic]`）。
  - 上限：驯契印 80%；镇王印 boss 90%，普通生物再 **+20 个百分点**（封顶 100%）。
  - **取消生命门槛**：生命值只影响概率，不再拦截「能否尝试」（`contractRequireHealthBelowPlayer` 等旧键保留但不再用于门禁）。
- **准心概率 HUD**：[TamingChanceOverlay](<../src/main/java/org/example/java/all_things_have_spirits/client/TamingChanceOverlay.java>) 在手持两印之一、准心瞄准生物时，于准心右侧实时显示概率（客户端用同步血量计算），显示区间夹在 0.01% ~ 100%；已是自己宠物的目标不显示。

## 新增配置（`[taming.dynamic]`）

`healthWeight=0.7` / `closenessWeight=0.3` / `contractMaxChance=0.8` / `royalMaxChance=0.9` / `royalNormalBonus=0.2` / `minDisplayChance=0.0001`。

## 新增回归

- base 新增 [TamingDynamicGameTests](game/java/org/example/java/all_things_have_spirits/regression/TamingDynamicGameTests.java) 5 条：残血概率更高、镇王印 boss ≤90%、普通生物 +20（差值等于配置）、无敌对目标回血、有目标/未驯服不回血。
- 同步更新旧用例：`TamingConfigGameTests` 的固定概率/生命门槛用例改为动态行为的确定性写法（强制必成/必败），`OwnedTamingGameTests` 的「野生满血生物」改为「普通付费尝试」。

命令与计数：

- `gradlew.bat runGameTestServer -PatsCompatTests --offline` → 61
- `python tests/verify-release.py --game-tests 61`

## 测试边界

- 概率与回血是服务端逻辑断言；HUD 是客户端渲染，**未做真机截图/手感实测**。`royalNormalBonus` 用「同为 20 血目标、接近度权重 1」把概率顶到 1 做确定性验证，属测试手段，不代表实际手感。
- 生命门槛取消后，满血 Boss 也可尝试（概率很低），这是本次有意变更。

# 村民 / 流浪商人：不断货 + 驯服失败涨价（2026-11-27）

## 内容

- **已驯服村民 / 流浪商人不断货**：[VillagerTrading.keepStocked](<../src/main/java/org/example/java/all_things_have_spirits/ai/seal/VillagerTrading.java>) 由 [TamingContractSealEvents](<../src/main/java/org/example/java/all_things_have_spirits/event/TamingContractSealEvents.java>) 的每秒服务端 tick 调用：对已封印的 `AbstractVillager` 把每个 `MerchantOffer` 的 `uses` 归零（`resetUses()`），并让流浪商人把 `despawnDelay` 刷新回 48000，从而不会自然消失。
- **驯服失败会涨价 + 生气粒子**：[TamingContractSealItem](<../src/main/java/org/example/java/all_things_have_spirits/item/TamingContractSealItem.java>) 的失败分支里，对村民 / 流浪商人调用 `VillagerTrading.angerOnFail`（对每个交易项 `addToSpecialPriceDiff`，`getCostA()` 会应用），并改用 `ParticleTypes.ANGRY_VILLAGER` 粒子和 `VILLAGER_NO` 音效；其它生物仍是原来的烟雾 + 熄灭音。

## 新增配置（`[taming.villager]`）

`neverOutOfStock=true` / `preventTraderDespawn=true` / `angerOnFail=true` / `angerPricePenalty=5`（每次失败对每项交易增加的价格点数）。

## 新增回归

新增 [VillagerTradingGameTests](game/java/org/example/java/all_things_have_spirits/regression/VillagerTradingGameTests.java) 4 条：已封印村民断货后补满、已封印流浪商人补满且刷新 despawnDelay、驯服失败让 `specialPriceDiff` 增加 `angerPricePenalty`、未封印村民不补货。

注意：1.20.1 的 `AbstractVillager#overrideOffers` 是空实现，测试里必须直接操作 `getOffers()` 返回的真实列表（生产逻辑本来就用 `getOffers()`，不受影响）。

命令与计数：

- `gradlew.bat runGameTestServer -PatsCompatTests --offline` → 65
- `python tests/verify-release.py --game-tests 65`

## 测试边界

- 涨价用 `MerchantOffer.getSpecialPriceDiff()` 断言（`getCostA()` 采用它）；粒子/音效是客户端表现，未做真机截图。不断货 / 防消失是服务端逻辑断言，未在真实整合包 GUI 交易面板里逐项点验。

# 驯服概率：玩家血量优势加分（2026-11-27）

在动态概率里新增一项：**玩家当前血量 > 目标当前血量**时，按「高出比例」最多再加 `healthAdvantageBonus`（默认 15 个百分点）。该加分**受各自上限约束**（用户选择）：驯契印仍 ≤80%、镇王印 boss ≤90%、镇王印普通 ≤100%。

- 实现：`SealPolicy.dynamicChance` 里 `edge = 1 - min(1, 目标当前血量 / 玩家当前血量)`，`chance += edge * healthAdvantageBonus`，最终 `min(chance, 各印上限)`。
- 配置：`[taming.dynamic] healthAdvantageBonus=0.15`。
- 回归：`TamingDynamicGameTests#healthAdvantageAddsCappedBonus`（残血目标 + 满血玩家 → 概率升高、差值 ≤15 个百分点、不破 80% 上限；玩家更低时不加分）。原有 `royalBonusAppliesToNormalMobs` 改为隔离该加分，仅验证镇王印 +20。

命令与计数：

- `gradlew.bat runGameTestServer -PatsCompatTests --offline` → 66
- `python tests/verify-release.py --game-tests 66`

# 生于混沌：混沌恶灵附身与主人继承（2026-11-27）

- 机制确认：`born_in_chaos_v1:spiritof_chaos` 攻击 `Monster` 时给目标挂 `born_in_chaos_v1:obsession`；目标带该效果死亡时，原版在原地 spawn 一只全新未驯服恶灵。
- **主动附身**：[ChaosSpiritEvents.tryActivePossession](<../src/main/java/org/example/java/all_things_have_spirits/event/ChaosSpiritEvents.java>) 由每秒服务端 tick 对每个已封印生物调用——若是已驯服恶灵，则就近给「同一主人的、其它已驯服宠物」施加执念（不造成伤害），并冒一点粒子。
- **继承主人**：`LivingDeathEvent` 最高优先级里，若死亡的是「有主 + 带执念」的生物，先移除执念（阻止原版生成未驯服恶灵），再由本模组在原地生成一只继承该主人的恶灵（已驯服）。
- 无硬依赖：全部按注册表 id 查询（`BornInChaosCompat`），未安装 Born in Chaos 时自动跳过。
- 配置 `[taming.chaos]`：`activePossession=true` / `possessionRadius=8` / `possessionDurationTicks=600` / `transferOwnerOnDeath=true`。
- 回归 [ChaosSpiritGameTests](game/java/org/example/java/all_things_have_spirits/regression/ChaosSpiritGameTests.java) 3 条：恶灵附身自己的宠物、不附身别人宠物、被附身宠物死亡生成继承主人的恶灵。测试实体设 `setNoAi(true)`，避免在并发批次里游荡干扰其它用例（曾导致 `infectedVillagerBecomesTamedZombieVillager` 偶发失败）。

命令与计数：

- `gradlew.bat runGameTestServer -PatsCompatTests --offline` → 69
- `python tests/verify-release.py --game-tests 69`

## 测试边界

- 附身 / 继承是服务端逻辑断言；实际整合包里恶灵的视觉、附身特效、以及宠物被附身后会被原版执念效果怎样影响，未做真机实测。

# 太阳鸟召唤继承 + 指南入书袋 + 宠物不伤动物（2026-11-27）

- **太阳鸟召唤的族人继承主人**：`SummonOwnerLinker` 新增 Mowzie's Mobs 规则：父 `mowziesmobs:umvuthi`（太阳鸟）→ 子 `mowziesmobs:umvuthana` / `umvuthana_crane` / `umvuthana_raptor` / `umvuthana_follower_raptor` / `_follower_player` / `_crane_player`（精确 id 从整合包 `mowziesmobs-1.8.2.jar` 的 lang 确认）。已驯服太阳鸟召唤出的族人是同一主人。
- **三本指南可放进古旧书袋并生效**：
  - 新增 [EnigmaticAddonsCompat](<../src/main/java/org/example/java/all_things_have_spirits/compat/EnigmaticAddonsCompat.java>)：反射把三本指南注册名追加到 `AntiqueBag.extraBookList`（书袋 `enigmaticaddons:antique_bag` 的「可存放」白名单），并通过 `AntiqueBagCapability.INVENTORY` 读取书袋内容。**该能力挂在玩家身上（`createProvider(LivingEntity)`），不是书袋物品栈**，所以从玩家取（并对物品栈兜底）；书袋里存的指南视为「携带」。
  - [GuideEffects.carried](<../src/main/java/org/example/java/all_things_have_spirits/ai/guide/GuideEffects.java>) 现在把「书袋里存的指南」也视为携带，故放进去仍生效。
  - 初始化时（commonSetup）调用 `installBagWhitelist(...)`；未安装该模组时反射失败自动跳过。
- **小动物友谊指南：宠物不伤害动物（无提示）**：`AnimalFriendshipEvents.shouldBlock` 新增一条静默分支——宠物（有主生物）的主人携带小动物友谊指南（或和平共处指南）时，其宠物对动物的伤害被取消，且**不发动作栏提示**；同时清理宠物锁定动物的目标。新增配置 `[guide] preventPetDamageToAnimals=true`。

## 回归与计数

- 新增 [AnimalFriendshipGameTests](game/java/org/example/java/all_things_have_spirits/regression/AnimalFriendshipGameTests.java) 2 条：携带指南时宠物打动物被静默拦截、无指南时宠物可伤害动物（对照）。
- `gradlew.bat runGameTestServer -PatsCompatTests --offline` → 71（连跑两次稳定）
- `python tests/verify-release.py --game-tests 71`

## 测试边界

- 太阳鸟 / 书袋依赖 Mowzie's Mobs 与神秘遗物扩展，**不在本地 compat-libs / 测试环境**，因此这两部分只做了构建与逻辑校验，未跑真机 GameTest；宠物不伤动物为服务端逻辑断言。

# 驯服生物三态模式切换（右键）（2026-11-27）

- 空手右键自己的驯服生物，循环 **跟随 → 待命 → 游荡 → 跟随**，动作栏显示当前模式。
  - 跟随：`SealedFollowOwnerGoal`（仅在 FOLLOW 模式启用）。
  - 待命：`SealedStayGoal` 以最高优先级占住 MOVE/LOOK，原地不动；可驯服宠物（狼/猫等）会坐下。
  - 游荡：关闭跟随，走生物自身的随机游荡；为避免原版宠物仍被原版 `FollowOwnerGoal` 拉着走，安装时会移除可驯服宠物的原版跟随目标。
- 存储：`SealedMobData` 的 `AtsSealMode`（默认 FOLLOW）。
- 不抢：村民/流浪商人（交易）、马类（骑乘）保留各自的右键行为；**诡厄巫法自有仆从 / 生物使用它自己的指令系统，不走本模组三态切换**（`GoetyOwnershipCompat.isNativeOwnedMob` 排除）。
- 配置：`[seal] modeSwitch=true`。
- 测试：新增 [SealedModeGameTests](game/java/org/example/java/all_things_have_spirits/regression/SealedModeGameTests.java) 2 条（右键三次循环 + 待命目标安装）。

命令与计数：

- `gradlew.bat runGameTestServer -PatsCompatTests --offline` → 73
- `python tests/verify-release.py --game-tests 73`

## 测试边界

- 模式行为是服务端逻辑断言；坐下 / 游荡的观感、以及狼 / 猫等原版宠物的真实手感未做真机实测。转换继承用例 `infectedVillagerBecomesTamedZombieVillager` 存在历史偶发（与本功能无关），本机连跑 3 次均通过。

# 小鸡喂食器合成配方（2026-11-27）

- 新增 `data/all_things_have_spirits/recipes/chicken_feeder.json`：3×3 有序合成

  ```
  P I P
  I S I
  P I P
  ```

  P = `minecraft:glass_pane`，I = `minecraft:iron_ingot`，S = `minecraft:wheat_seeds` → `all_things_have_spirits:chicken_feeder` ×1。
- 新增 [RecipeLoadedGameTests](game/java/org/example/java/all_things_have_spirits/regression/RecipeLoadedGameTests.java)：断言存在产出小鸡喂食器的合成配方（已通过，确认配方被数据包加载）。
- 顺带稳定两处历史 flaky 测试：`infectedVillagerBecomesTamedZombieVillager` 改为取“离村民最近的僵尸村民”；`listAppliesToSummonInheritance` 改为先设黑名单再放孩子（避免生成时自动认领抢先一步）。

命令与计数：

- `gradlew.bat runGameTestServer -PatsCompatTests --offline` → 74（连跑两次稳定）
- `python tests/verify-release.py --game-tests 74`


# 宠物击杀计入玩家统计与 FTB Quests 击杀任务（2026-11-28）

## 原因与修复

原版把一次击杀分两条路径记账，宠物两条都吃不到：

1. `Entity#killedEntity` 只对「**直接击杀者**」调用 —— 宠物击杀时它落在这只宠物身上（默认空实现），
   所以 `minecraft.killed:<生物>` 永远记不到玩家；
2. `LivingEntity#die` 里 `getKillCredit()` 拿到的是 `lastHurtByPlayer`，**没有玩家伤害过目标时回落到 `lastHurtByMob`（宠物本身）**，
   于是 `awardKillScore`（`minecraft:mob_kills`、计分板击杀数、`player_killed_entity` 判据）也记不到玩家。

FTB Quests 的「击杀任务」更直接：`FTBQuestsEventHandler#playerKill` 只看
`source.getEntity() instanceof ServerPlayer`，宠物击杀时那不是玩家，任务进度永远不动。

[PetKillCreditEvents](<../src/main/java/org/example/java/all_things_have_spirits/event/PetKillCreditEvents.java>) 在
`LivingDeathEvent`（`LOWEST`）里统一补齐：

- `owner.killedEntity(level, victim)` → `minecraft.killed:<生物>`（原版只发直接击杀者，这里总补）；
- `owner.awardKillScore(victim, 0, source)` → `minecraft:mob_kills` + 计分板击杀数 + `player_killed_entity` 判据，
  **只在击杀信用不是玩家时补**（主人自己补过刀的那次由原版记，不翻倍）；
- [FtbQuestsCompat](<../src/main/java/org/example/java/all_things_have_spirits/compat/FtbQuestsCompat.java>) 反射补
  FTB Quests 击杀任务：`ServerQuestFile.INSTANCE.collect(KillTask.class)` → `getOrCreateTeamData(owner)` →
  逐个 `progress < maxProgress` 且 `canStartTasks(quest)` → `task.kill(teamData, victim)`，与 FTB 自己的循环一致。
  任务列表按 5 秒缓存；未安装或结构改名时静默跳过。

不动掉落与经验：`killed_by_player` 的 loot 条件保持原版（给宠物农场开玩家击杀掉落属于玩法改动）。
整段可用配置 `petKillsCountForOwner`（默认 true）关掉。

## 新增回归

[PetKillCreditGameTests](<game/java/org/example/java/all_things_have_spirits/regression/PetKillCreditGameTests.java>) 新增 3 条，base 套件 74 → **77**：

- 封印狼击杀僵尸 → 主人 `minecraft.killed:minecraft.zombie` 与 `minecraft:mob_kills` 各 +1；
- 主人先打过目标（`setLastHurtByPlayer`）再由宠物补刀 → 两条统计各只 +1（不翻倍）；
- `petKillsCountForOwner=false` 时两条统计都不变（finally 里 `Config.resetToDefaults()` 复原）。

## 命令与计数

```powershell
$env:JAVA_HOME='D:\JAVA'
python tests/create-template.py
.\gradlew.bat runGameTestServer -PatsCompatTests --offline   # 77
.\gradlew.bat cleanCompileJava cleanProcessResources build --offline
python tests/verify-release.py --game-tests 77               # PASS
```

## 测试边界

- 统计断言用真实 `ServerStatsCounter`（`Stats.CUSTOM.get(Stats.MOB_KILLS)` 与 `Stats.ENTITY_KILLED`），
  但玩家是模拟 `ServerPlayer`，不是真实登录客户端，没有真实统计界面 / 多人同步验证。
- **FTB Quests 的反射桥没有进本地 GameTest**：`build/compat-libs` 里没有 FTB Quests / FTB Library / FTB Teams / Architectury，
  只按 [FTB-Quests 仓库](https://github.com/FTBTeam/FTB-Quests) 的 `1.20.1/main` 与 `1.20.1/dev` 源码核对了 7 个反射目标
  （`ServerQuestFile.INSTANCE`、`collect(Class)`、`getOrCreateTeamData(Entity)`、`KillTask#kill`、
  `TeamData#getProgress`、`TeamData#canStartTasks`、`Task#getMaxProgress`）。
  真实整合包里的任务完成效果尚未实测；若 FTB 改结构，本桥会静默失效但统计与成就仍生效。
- 未验证宠物农场对玩家击杀掉落的实际影响（本次刻意不改掉落）。


# 转仆从时保留属性与状态效果（诡厄巫法）（2026-11-28）

## 原因与修复

[GoetyServantCompat.convert](<../src/main/java/org/example/java/all_things_have_spirits/compat/GoetyServantCompat.java>) 用
`servantType.create(level)` 新建仆从实体，只搬了位置 / 朝向 / 动量 / 名称 / 装备 / 持久化 NBT / 主人，
外加「按比例继承当前血量」。新实体只会拿到**自身类型的默认属性**，于是：

- 用 `/attribute ... modifier add` 加的额外最大生命（例：24 → 300）在仆从身上消失；
- 用 `/attribute ... base set` 改过的基础值同样消失；
- `getActiveEffects()` 里的 buff 从头到尾没被搬过，直接清空。

现在替换时补三步（顺序重要）：

1. `servant.getAttributes().assignValues(original.getAttributes())` —— 与原版玩家复活时复制属性是同一套逻辑，
   **基础值与修饰符一起搬**，只覆盖两边都有的属性（`AttributeInstance#replaceFrom`）；
2. 复制全部 `MobEffectInstance`（`new MobEffectInstance(effect)` 拷贝构造，保留倍率与剩余时长）；
3. 最后才按比例写当前血量 —— 此时 `getMaxHealth()` 已同步，比例算出来就是原来的绝对值。

取舍：仆从类型自身的基础属性若与原生物不同（Goety 对仆从做过数值调整），会被原生物的值覆盖 ——
宠物保持「你驯服时那只生物的样子」。

## 新增回归（可选 Goety 套件）

[GoetyServantAttributeGameTests](<goety-game/java/org/example/java/all_things_have_spirits/regression/GoetyServantAttributeGameTests.java>)
3 条，直接对真实 `goety:zombie_servant` 调 `GoetyServantCompat.convert`：

- 指令加 280 点 `max_health` 修饰符、当前血量 150 → 仆从 `getMaxHealth()` = 300、血量 150；
- `setBaseValue(300)` → 仆从 300 血且满血；
- 速度 II + 抗性 III → 仆从保留倍率（1 / 2）与时长（> 500 tick）。

## 命令与计数

```powershell
.\gradlew.bat runGameTestServer -PatsCompatTests --offline   # 77
.\gradlew.bat runGameTestServer -PatsGoetyTests --offline     # 104（77 + 27）
.\gradlew.bat cleanCompileJava cleanProcessResources build --offline
python tests/verify-release.py --game-tests 77               # PASS
```

## 测试边界

- `sealedPiglindoesnottargetowner` 在第一次 Goety 套件运行里偶发失败（同命令第二次全绿），属既有的 Brain 索敌并行批次抖动，与本次改动无关。
- 属性与效果是服务端断言；未在真实整合包里核对 Goety 自身数值配置（`AttributesConfig`）、仆从 GUI 显示或客户端血条。
- 本次未新增「印入口 + 转换」整链断言；既有 `GoetyApostleGameTests` 仍覆盖真实驯服入口与血量比例。

# 新物品：狂野狩猎指南（2026-12-01）

## 需求与实现

物品 `wild_hunt_guide`（[WildHuntGuideItem](<../src/main/java/org/example/java/all_things_have_spirits/item/WildHuntGuideItem.java>)）：

- **在物品栏生效**：主背包 / 副手 / 「古旧书袋」（与另外三本指南同一口径：书袋本身必须在背包或末影箱里才算）；
- **宠物每杀死一种新的敌人 +1 档**：僵尸、骷髅、蜘蛛……各算一种（口径是原版 `monster.Enemy`，
  动物与玩家不算）。记录写在指南物品自己的 NBT（`AtsHuntedTypes`，String 列表），所以指南跟着玩家走、
  进了书袋也不会丢进度；同一种只记一次；
- **每档的加成只作用于宠物**：`+1% 全伤害`、`+1.5% 最大生命`（默认值，见 `[guide]` 的
  `wildHuntDamagePerType` / `wildHuntHealthPerType`）；
- **按住 Shift 罗列击杀过的生物**，超过 10 种时每 700 ms 向下滚一格（到末尾绕回开头）。

实现分三层：

1. [WildHuntGuideItem](<../src/main/java/org/example/java/all_things_have_spirits/item/WildHuntGuideItem.java>)：
   NBT 读写（`huntedList` / `huntedCount` / `recordHunt`）、滚窗纯函数 `scrollStart(count, millis)`、Shift 浮动提示。
   浮动提示每帧重建（`AbstractContainerScreen#getTooltipFromContainerItem`），所以按墙钟滚动就能看到动画。
2. [WildHuntGuideEffects](<../src/main/java/org/example/java/all_things_have_spirits/ai/guide/WildHuntGuideEffects.java>)：
   `findGuide`（含书袋，走新增的 [EnigmaticAddonsCompat.findItemInBag](<../src/main/java/org/example/java/all_things_have_spirits/compat/EnigmaticAddonsCompat.java>)）、
   `recordKill`、`damageMultiplier`、`applyToPet`（最大生命的 `MULTIPLY_TOTAL` 修饰符，固定 UUID，幂等）。
3. [WildHuntGuideEvents](<../src/main/java/org/example/java/all_things_have_spirits/event/WildHuntGuideEvents.java>)：
   每 20 tick 把宠物加成同步成主人指南里的种类数（指南被丢掉 / 收起就清掉，并把当前血量夹回上限）；
   `LivingDamageEvent` 里按种类数放大宠物造成的伤害。

伤害走事件而不是 `ATTACK_DAMAGE` 属性：`LivingDamageEvent#setAmount` 是最终伤害的最后一站，
近战、投射物、爆炸一视同仁，正好对应「全伤害」。动手方用 `GuideEffects.responsibleLiving` 解析主人链
（投射物 / TNT 归到发射者），并且要求目标不是这只宠物、也不是它主人本身。

## 新增回归（基础套件）

[WildHuntGuideGameTests](<game/java/org/example/java/all_things_have_spirits/regression/WildHuntGuideGameTests.java>) 4 条：

- `guideRecordsDistinctEnemyTypes`：宠物杀僵尸记 1 种、再杀一只僵尸仍是 1 种、杀骷髅变 2 种、杀猪不变；
- `guideRaisesPetMaxHealthAndClampsBack`：10 种 → 狼 8 血变 9.2 血；档位归零后回 8 血且当前血量被夹回；
- `guideScalesPetDamage`：同一只狼带指南打僵尸的掉血明显高于拔掉指南后的掉血，且倍率≈1.1；
- `tooltipScrollsPastTenTypes`：`scrollStart` 在 ≤10 种时不滚动、>10 种时逐格推进并在末尾绕回。

写测试时踩到一个坑：`Inventory#add(stack)` 内部会 `split`，调用方手里的引用当场变成 0 个，
所以断言必须拿背包里那一份（`WildHuntGuideEffects.findGuide(owner)`），不能拿 `add` 之前的引用。

## 命令与计数

```powershell
.\gradlew.bat runGameTestServer -PatsCompatTests --offline   # 81（77 + 4）
.\gradlew.bat runGameTestServer -PatsGoetyTests --offline     # 108（81 + 27）
.\gradlew.bat cleanCompileJava cleanProcessResources build --offline
python tests/verify-release.py --game-tests 81               # PASS
```

## 测试边界

- **书袋路径没有本地 GameTest**：`build/compat-libs` 里没有 Enigmatic Addons，`findItemInBag` 走的是与另外三本指南同一套反射桥，
  只在装有该模组的环境里才会真正命中；无该模组时静默返回空堆栈。
- 浮动提示的滚动只有纯函数单测 + 代码路径核对（`AbstractContainerScreen#renderTooltip` 每帧重建提示），
  **没有真实客户端按键 / 渲染验证**（仓库里没有客户端 GameTest）。
- 贴图是脚本生成的 16×16 占位图（书的轮廓 + 三道爪痕），用户可自行替换
  `assets/all_things_have_spirits/textures/item/wild_hunt_guide.png`，模型只引用该路径，替换不需要改代码。
- 配方是占位：无序合成 `wolf_fang` + `minecraft:book` + `minecraft:gunpowder` + `minecraft:bone`，
  可按整合包需要改 `data/all_things_have_spirits/recipes/wild_hunt_guide.json`。
- 「全伤害」只放大 `LivingDamageEvent` 的数值，不减伤、不影响掉血以外的结算（击退 / 火焰等原版行为不变）。
