# 万物有灵（All Things Have Spirits） — Minecraft 1.20.1 Forge 项目

- Minecraft 1.20.1 / Forge 47.4.29 / ForgeGradle 6 / Gradle 8.8 / Java 17
- 本工作区原本只有源码与构建配置，缺少 Gradle 引导文件；现已补全，`build` 与 `runClient` 均已验证通过。

## 环境要求

- JDK 17（本机 `D:\JAVA`，17.0.11）
- 首次构建需要网络：Forge Maven / Mojang 依赖与客户端资源（资源约 600MB，首次 `runClient` 会下载，之后走缓存）

## 常用命令

```powershell
.\gradlew.bat build          # 编译 + 打包
.\gradlew.bat runClient      # 启动带 mod 的开发客户端
.\gradlew.bat runServer      # 启动带 mod 的专用服务端
```

构建产物：`build/libs/all_things_have_spirits-1.0-SNAPSHOT.jar`

## 本次补全的文件

| 文件 | 说明 |
|---|---|
| `gradlew`、`gradlew.bat`、`gradle/wrapper/gradle-wrapper.jar` | Gradle 引导脚本与 wrapper（从 `F:\npf_extend` 复制） |
| `gradle/wrapper/gradle-wrapper.properties` | 固定 Gradle 8.8，`distributionUrl` 指向腾讯镜像（本机 `services.gradle.org` 不可达，8.8 镜像包已在 `~/.gradle/wrapper/dists` 缓存） |
| `src/main/resources/assets/all_things_have_spirits/lang/en_us.json`、`zh_cn.json` | 物品名与创造标签页标题（标签页中英文都是「万物有灵」） |

> MCreator 模板自带的示例方块/示例物品（`example_block` / `example_item` / `example_tab`）以及它们的 blockstate、模型文件**已删除**，现在模组里没有示例物品。

此前缺失这些资源时，启动日志会报 `missing model` / `FileNotFoundException`；补全后已无该 warning。

## 说明

- 模组显示名已改为 **万物有灵**：`gradle.properties` 的 `mod_name` 用 Unicode 转义写成 `\u4e07\u7269\u6709\u7075`，构建时展开到 `META-INF/mods.toml` 的 `displayName`（UTF-8）。`mod_id` 仍是 `all_things_have_spirits`，注册名/存档/配方不受影响。
- 创造模式标签页：注册名 `all_things_have_spirits:tab`，标题走 `itemGroup.all_things_have_spirits.tab`，**中英文语言文件都填「万物有灵」**（想英文环境显示英文，把 `en_us.json` 里那条改成 `All Things Have Spirits` 即可）。标签页图标 = 狼牙，内容 = 狼牙 / 远古狼牙 / 四种马掌。模板原来没有设置标题，标签页会显示空白，现在已显式 `.title(...)`。
- 模组列表里的名字（`mods.toml` 的 `displayName`）是全局的，Forge 不支持按语言切换。
- 替换物品材质：直接覆盖下面两个 PNG（保持文件名不变，建议 16×16），模型/代码都不用改；改完 `gradlew build` 或 IDEA 里 Rebuild 即可生效。
- 主类 `org.example.java.all_things_have_spirits.All_things_have_spirits` 注册了 `wolf_fang` / `ancient_wolf_fang` / 四种马掌 / 创造标签页 `tab`；`BLOCKS` 注册器随示例方块一起删掉了（模组目前没有方块）。
- 若腾讯镜像不可用，把 `gradle/wrapper/gradle-wrapper.properties` 的 `distributionUrl` 改回 `https\://services.gradle.org/distributions/gradle-8.8-bin.zip` 即可。
- 仓库当前还没有提交（`git status` 里是待提交的新文件）。

## 物品

| 注册 ID | 中文名 | 英文名 | 贴图 |
|---|---|---|---|
| `wolf_fang` | 狼牙 | Wolf Fang | `assets/all_things_have_spirits/textures/item/wolf_fang.png` |
| `ancient_wolf_fang` | 远古狼牙 | Ancient Wolf Fang | `assets/all_things_have_spirits/textures/item/ancient_wolf_fang.png` |
| `iron_horseshoe` | 铁马掌 | Iron Horseshoe | `assets/all_things_have_spirits/textures/item/iron_horseshoe.png` |
| `golden_horseshoe` | 金马掌 | Golden Horseshoe | `assets/all_things_have_spirits/textures/item/golden_horseshoe.png` |
| `diamond_horseshoe` | 钻石马掌 | Diamond Horseshoe | `assets/all_things_have_spirits/textures/item/diamond_horseshoe.png` |
| `netherite_horseshoe` | 下界合金马掌 | Netherite Horseshoe | `assets/all_things_have_spirits/textures/item/netherite_horseshoe.png` |
| `frisbee` | 飞盘 | Frisbee | `assets/all_things_have_spirits/textures/item/frisbee.png` |
| `animal_friendship_guide` | 小动物友谊指南 | Animal Friendship Guide | `assets/all_things_have_spirits/textures/item/animal_friendship_guide.png` |
| `environmental_guide` | 环境保护指南 | Environmental Guide | `assets/all_things_have_spirits/textures/item/environmental_guide.png` |
| `peace_guide` | 和平共处指南 | Guide to Peaceful Coexistence | `assets/all_things_have_spirits/textures/item/peace_guide.png` |

- 狼牙两项是普通材料物品（默认 64 堆叠）；四种马掌是 1 堆叠的装备物品。都已加入创造模式标签页「万物有灵」。
- 狼牙两项的**当前**贴图为 16×16、透明底；所有不透明像素的 RGB 都取自 `色卡.png` 里的 45 个颜色（已用脚本校验，非色板颜色为 0）。你替换材质后以新图为准。
  - 狼牙用 6 色：`#212121 #493615 #896727 #aa8831 #ffff87 #ffffce`
  - 远古狼牙用 10 色：`#000000 #2a1542 #5c2063 #6c6c6c #9a9a9a #494949 #effbff #5d539e #1e8a77 #2bc7ac`

## 狼牙掉落：驯服的狼长大

已驯服的狼从小长成成年时，会在脚下掉 **1~2 个狼牙**。

- 实现：`mixin/AgeableMobMixin.java` 注入 `AgeableMob#ageBoundaryReached()`（已用 javap 确认：只有 `AgeableMob.setAge(int)` 在年龄跨过 0 时调用它，`Animal`、`Wolf` 都没有覆写），已注册到 `all_things_have_spirits.mixins.json` 的 common `mixins` 列表。
  - 只在服务端、且 `isBaby()` 为 false（也就是刚长成成年）时触发；变成幼年那一侧跳过；
  - `instanceof Wolf && wolf.isTame()` 才掉，未驯服的狼不掉；
  - 数量 `1 + random.nextInt(2)`（1 和 2 各 50%），`spawnAtLocation(new ItemStack(WOLF_FANG, count))` 掉在脚下，自带默认拾取延迟。
- 不会误触发：成年狼 `setAge(0)`、读档载入成年狼（0→0 不跨界）、把成年狼改回幼年、客户端同步，都不掉；同一次成年只掉一次。
- 实测（`gradlew runServer` 临时钩子，跑完已删）：5 只驯服幼狼长大 `counts=[2, 2, 1, 1, 1]`；再 `setAge(0)` 一次仍 `[2, 2, 1, 1, 1]`（不重复掉）；未驯服幼狼长大 `0`；成年狼 `setAge(0)` `0`；成年改幼年 `0`。

## 马背包：马掌槽

- `马蹄铁.png` 只作为**空槽图标/底图**，不再作为物品。
- 可用物品是四种马掌（`HorseshoeItem`，1 堆叠）：`iron_horseshoe` / `golden_horseshoe` / `diamond_horseshoe` / `netherite_horseshoe`。
- 用 Mixin 在原版马背包菜单里追加槽位：
  - 位置 `(8, 54)`，正好在马铠槽 `(8, 36)` 下面；底图只用 `textures/gui/container/inventory.png` 的 `(7, 83)` 18×18 标准空槽边框（和玩家背包槽同款）；
  - **不要**用 `horse.png`：那份 GUI 贴图在 `(18, 220)` 带一个鞍的剪影，画上去就成了"马蹄铁材质上叠了鞍的纹理"（之前那个重叠 bug 的来源）；
  - 空槽时叠加 `textures/gui/horseshoe_slot_icon.png` 的马蹄铁图标；放入马掌后隐藏图标，只画物品本身；
  - 只接受四种马掌，最多 1 个；
  - 槽位容器独立于原版马容器，不影响鞍/马铠/箱子储物格。
- 数据：容器内容随马实体 NBT 保存/读取（键 `HorseshoeItem`），马死亡时掉落。
- 相关文件：
  - `horseshoe/HorseshoeItem.java`、`HorseshoeCarrier.java`、`HorseshoeSlot.java`
  - `mixin/AbstractHorseMixin.java`、`mixin/HorseInventoryMenuMixin.java`、`mixin/AbstractContainerMenuInvoker.java`
  - `mixin/client/HorseInventoryScreenMixin.java`、`mixin/client/AbstractContainerScreenAccessor.java`
  - `all_things_have_spirits.mixins.json`（`compatibilityLevel = JAVA_17`）
- 已验证：
  - 服务端构造马菜单：`slots=39`（原版 2 + 玩家 36 + 马掌 1），最后槽是 `HorseshoeSlot` 位于 `(8,54)`；`mayPlace` 对铁/金/钻石/下界合金马掌都是 `true`，对石头是 `false`；
  - NBT 往返：放入铁马掌 → `saveWithoutId` → 新马 `load` → `persisted=true, loadedItem=iron_horseshoe`；
  - `gradlew build` 成功，jar 的 manifest 含 `MixinConfigs: all_things_have_spirits.mixins.json`，refmap 已打进 jar。
- 装备加成（`HorseshoeItem` 构造参数 → `AbstractHorseMixin` 用 `AttributeModifier` 实现：护甲 `ADDITION`、移动速度 `MULTIPLY_TOTAL`，只在服务端计算，换/取时移除旧修饰符）：

| 马掌 | 护甲值 | 移动速度 |
|---|---|---|
| 铁马掌 `iron_horseshoe` | +2 | +12% |
| 金马掌 `golden_horseshoe` | +1 | +18% |
| 钻石马掌 `diamond_horseshoe` | +3 | +18% |
| 下界合金马掌 `netherite_horseshoe` | +4 | +22% |

- shift+左键快捷移动：背包里任意一种马掌 → 马掌槽（槽空时）；马掌槽里的马掌 → 玩家背包。马掌槽用 `instanceof HorseshoeSlot` 定位，玩家区间 = `[马容器大小, 马掌槽下标)`，驴/骡/羊驼的箱子格子不会被误当成玩家背包。
- 锻造台配方：`data/all_things_have_spirits/recipes/netherite_horseshoe_smithing.json`（`smithing_transform`）
  - 模板：`minecraft:netherite_upgrade_smithing_template`
  - 底物：`all_things_have_spirits:diamond_horseshoe`
  - 添加物：`minecraft:netherite_ingot`
  - 产物：`all_things_have_spirits:netherite_horseshoe`
- 本次收尾验证（2026-11-17，`gradlew runServer` 临时钩子日志 + `gradlew build`，验证用的 `debug/DebugHorseSlotTest.java` 已删除）：
  - 配方加载：`recipe present=true type=smithing`（`smithing_transform`），jar 内含 `netherite_horseshoe_smithing.json`；
  - 菜单：`slots=39`，最后槽是 `HorseshoeSlot(8,54)`，`mayPlace` 铁/金/钻石/下界合金=`true`、石头=`false`；
  - shift 移入：槽内 `iron_horseshoe`、玩家槽清空、`armor=2.0`、`speed=0.252`（0.225×1.12）；
  - shift 移出：槽空、玩家拿到物品、`armor=0.0`、`speed=0.225`（回落到基础值）；
  - 四材质实测：金 `1.0 / 0.2655`、钻石 `3.0 / 0.2655`、下界合金 `4.0 / 0.2745`；
  - NBT 往返：`persisted=true loadedItem=netherite_horseshoe armor=4.0 speed=0.2745`；
  - `gradlew build` 成功；jar 里 `HorseInventoryScreenMixin.class` 只引用 `inventory.png` / `horseshoe_slot_icon.png`，**不再出现 `horse.png`**。
- 界面效果用原版 `horse.png`/`inventory.png` 按相同坐标离屏合成确认：空槽 = 原版空槽边框 + 灰色马蹄铁图标，放入后只画物品本身，没有鞍纹理；**真机 GUI 截图未做**，进游戏右键已驯服的马即可确认。

## 金骨头 / 金鳕鱼

用金苹果的配色重绘的两件金制材料物品，形状保持原版骨头和鳕鱼，只替换颜色为金苹果调色板：

| 物品 | 说明 |
| --- | --- |
| 金骨头 Golden Bone | 金苹果配色重绘的骨头，**稀有品质**，材料物品 |
| 金鳕鱼 Golden Cod | 金苹果配色重绘的金色鳕鱼，带金属高光（左上受光、下腹暗金包边），**稀有品质**，材料物品 |

两件物品都在「万物有灵」创造标签页中。

### 合成

| 产物 | 材料 |
| --- | --- |
| 金骨头 ×1 | 8 × 金锭 + 1 × 骨头（骨头放九宫格正中间） |
| 金鳕鱼 ×1 | 8 × 金锭 + 1 × 鳕鱼（鳕鱼放九宫格正中间） |

### 用途

- **金骨头**：右键任意狼——**100% 一次驯服**（认你为主、自动坐下），并同时获得与金苹果相同的药水效果（生命恢复 II 5 秒 + 伤害吸收 I 120 秒）。
- **金鳕鱼**：右键任意猫——**100% 一次驯服**，并获得同样的药水效果。
- 已驯服的宠物再喂只刷新药水效果，不会改变主人；金骨头对猫、金鳕鱼对狼无效；创造模式不消耗物品。
- 拿金骨头 / 金鳕鱼右键**自己已驯服的**狗 / 猫时是**喂食**，不会再触发原版「右键切换坐下」；空手右键切换坐姿的原版行为保留。
- 两件物品都是**稀有（Rare）品质**，物品名显示为青色。

## 飞盘

右键掷出，飞出去撞方块会来回弹跳，过一会儿自动飞回手里（模仿 27.1 前瞻里的飞盘）。穿过生物会打掉 1 点血；旁边有自己的驯服的狗时，狗会追上去跳起来把飞盘叼在嘴里（冒心形粒子），再跑回来把飞盘交给你。合成：橡木木板摆成菱形（上下左右各 1 个、中间空）→ 1 个飞盘。

- 物品：`frisbee/FrisbeeItem.java`（`stacksTo(1)`）。右键：在玩家眼睛高度生成飞盘实体，`shootFromRotation(..., 1.6F, 0.3F)` 掷出，普通模式消耗 1 个（创造不消耗），10 tick 冷却，音效 `SoundEvents.TRIDENT_THROW`。
- 实体：`frisbee/FrisbeeEntity.java`，`ThrowableItemProjectile` 子类，注册名 `all_things_have_spirits:frisbee`（`MobCategory.MISC`，0.4×0.4，`clientTrackingRange(8)`、`updateInterval(1)`）。
  - `setNoGravity(true)`：直线飞，只有原版的 0.99 空气阻力；
  - 撞方块（`onHitBlock`）：按命中面把该轴速度取反并 ×0.85，沿法线推出 0.1 格，音效 `TRIDENT_HIT_GROUND`；这就是“来回弹跳”；
  - 弹够 6 次或飞满 60 tick（3 秒）后转回旋（`DATA_RETURNING` 同步给客户端）：每 tick 把速度朝投掷者偏，靠近 1.5 格时把飞盘塞回投掷者背包（背包满就掉在脚边），音效 `TRIDENT_RETURN`；
  - 兜底：回旋 20 秒还没追上玩家就掉在原地；返回状态/反弹次数/存活时间都存 NBT（读档继续回旋）。
  - 穿怪伤害（`onHitEntity`）：飞行穿过生物时造成 1 点（半颗心）伤害，伤害源 `damageSources().thrown(this, owner)`，同一个生物 10 tick 内只吃一次，不打投掷者本人、也不打投掷者自己的驯服宠物，音效 `TRIDENT_HIT`；命中不改变速度，继续往前飞，回旋阶段不造成伤害。
  - 被狗叼住时 `tick()` 直接返回：位置由狗带着走、不再飞也不再计时。
- 渲染：`frisbee/client/FrisbeeRenderer.java`，用 `ItemRenderer.renderStatic` 画物品模型，Y 轴每 tick 转 36°、X 轴 90° 放平，看起来就是旋转的飞盘；渲染器在 `FrisbeeClientEvents` 里通过 `EntityRenderersEvent.RegisterRenderers` 注册。
- 狗叼飞盘：`frisbee/WolfFetchFrisbeeGoal.java`，通过 `mixin/WolfMixin.java` 在 `Wolf.registerGoals` 末尾加进狗的 `goalSelector`（优先级 2）。
  - 只对**驯服且坐着以外**的狗生效，只追自己主人扔出的飞盘（32 格内、没被别人叼着），追踪目标会记住，不会每 tick 重新搜；
  - **寻路要按狗自己的地面高度**：`getNavigation().moveTo(frisbee.getX(), wolf.getY(), frisbee.getZ(), 1.35)`，每 10 tick 重算一次路径。飞盘飞行时中心在离地 1.5 格左右，直接把飞盘的 y 交给寻路会求不到路径（狗原地不动 / 只在飞盘掉到地面或靠近玩家时才动）；
  - 距离 <3 格且落地时 `getJumpControl().jump()` 起跳；距离 <1.5 格时 `frisbee.startRiding(wolf, true)` 把飞盘变成狗身上的乘客（这就是“叼在嘴里”），并发 7 颗 `ParticleTypes.HEART`；
  - 叼住后改为朝投掷者 `moveTo(owner, 1.2)`，距离 <2.45 格时 `deliverTo(owner)` 把飞盘塞回你的背包（背包满掉在脚边）；20 秒还没送到（找不到人）就掉在狗脚下；
  - 渲染：`FrisbeeRenderer` 检测到 `getVehicle() != null` 时不再自转，而是按**狗头朝向**算出嘴的位置再画：`getPosition(partialTicks)` + `Vec3.directionFromRotation(0, getYHeadRot()) * 0.62`（前伸到鼻子外面）+ `bbHeight * 0.58`（约 0.49 格高，原版狼头模型框是 y 10.5~16.5、前脸 z=-9，正好是嘴的高度/前沿），再减去飞盘自身位置得到位移；缩到 0.7 平放，看起来就是叼在嘴里。
- 已加入创造模式标签页「万物有灵」。
- 合成：`data/all_things_have_spirits/recipes/frisbee.json`，`crafting_shaped`，橡木木板（`minecraft:oak_planks`）摆菱形 → 1 个飞盘。
- 验证（`gradlew runServer` 临时钩子，已验证后删除；在 y=100 清出场地并左右各放一堵石墙，速度 0.45 向 +X 掷出）：
  - 物品/实体注册均为 `true`；
  - `bounce#1 at tick 11 pos=4.36 motion=-0.34`（撞 x=5 的墙后反向）、`bounce#2 at tick 39 pos=-3.46 motion=0.22`（撞 x=-5 的墙再反向）；
  - `returning at tick 61`（满 60 tick 转回旋），同一 tick 距离投掷者 <1.5 格 → 飞盘实体移除、玩家背包里拿到飞盘（`inventoryHasFrisbee=true`）；
  - `gradlew runClient` 启动日志：`Auto-subscribing ...FrisbeeClientEvents to MOD`，无模型/贴图缺失报错、无异常。
  - 狗叼飞盘验证（临时钩子，直接调 `WolfFetchFrisbeeGoal` 的 `canUse/start/tick`，把狗和飞盘贴在一起跳过寻路）：`goal.canUse=true` → `after catch: wolfCarrying=true` → `after deliver: playerHasFrisbee=true frisbeeRemoved=true wolfCarrying=false`；没驯服的狗 `canUse=false`；
  - 穿怪伤害验证：猪 10.0 → 9.0（正好 -1），同一 tick 后飞盘还活着继续飞；
  - 配方验证：`recipe present=true type=crafting result=frisbee x1`。
- 还没做：真机手感（速度/弹跳次数/回旋时长、狗追飞盘的距离）需要你试一下，再告诉我调数值。

## 物品：万灵归咫尺（all_souls_within_reach）

金色旗帜造型的绑定信物：把宠物「收进」咫尺之间，无论多远都能唤回。

| 属性 | 值 |
| --- | --- |
| 注册名 | `all_things_have_spirits:all_souls_within_reach` |
| 中文名 / 英文名 | 万灵归咫尺 / All Souls Within Reach |
| 堆叠 | 1（耐久物品天然不堆叠） |
| 耐久 | 16 |
| 获取 | 创造模式「万物有灵」页签，或 `/give @s all_things_have_spirits:all_souls_within_reach`；**没有合成配方** |

- **绑定**：右键「有主人且主人是自己」的生物即可绑定（狼、猫、鹦鹉、马/驴/骡/羊驼等，按原版主人关系判定）；别人的宠物只提示不绑定；**一件信物最多绑 10 只**，满了再右键只提示不绑定。
- **解绑**：**潜行 + 右键已绑定的宠物**解绑这一只，tooltip 会写这条提示。
- **发光**：手持（主手或副手）该物品时，所有绑定宠物持续获得原版发光效果（**1 秒**刷新一次），收起后 1 秒内消失。
- **召唤**：按住右键 **1 秒**（20 tick）把**当前维度所有绑定宠物**传送到身边，**同维度任意距离**都行；一次召唤动作**只扣 1 点耐久**（只有至少一只真的被传送时才扣），宠物都在身边（<4 格）或都在其他维度时不扣耐久。
- **限制**：跨维度不生效（宠物在下界/末地时只会提示「找不到绑定的宠物」）；宠物所在区块未加载时按上次记录的位置尝试加载一次再传送，仍失败则只提示、不扣耐久；创造模式召唤不消耗耐久。
- 实现：[AllSoulsWithinReachItem](src/main/java/org/example/java/all_things_have_spirits/item/AllSoulsWithinReachItem.java)（绑定 / 召唤 / 耐久 / tooltip）与 [AllSoulsEvents](src/main/java/org/example/java/all_things_have_spirits/event/AllSoulsEvents.java)（右键事件抢先处理 + 手持发光刷新）。

## 箱子掉落：马掌

原版箱子里按概率刷出马掌，用 Forge 的**全局掉落修饰器**实现（不改写原版战利品表，所以不会和其他模组的箱子改动打架）：

- 序列化器：`loot/AddItemLootModifier.java`（继承 `LootModifier`，codec 版）+ `loot/ModLootModifiers.java` 注册成 `all_things_have_spirits:add_item`（注册到 `ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS`，主类构造里 register）。
- 每个箱子一个 JSON：`data/all_things_have_spirits/loot_modifiers/*.json`，条件 = `forge:loot_table_id` + `minecraft:random_chance`；清单在 `data/forge/loot_modifiers/global_loot_modifiers.json`（`replace: false`，Forge 会把各模组的这份文件按资源栈合并，不会互相覆盖）。
- 坑：`forge:loot_table_id` 的字段名是 **`loot_table_id`**，写成 `loot_table` 会解码失败（日志：`Missing loot_table_id, expected to find a string`，修饰器被丢弃、箱子一个都不掉）。

| 马掌 | 箱子（战利品表） | 概率 |
|---|---|---|
| 铁马掌 | 地牢 `chests/simple_dungeon` | 20% |
| 铁马掌 | 铁匠铺（村庄武器匠小屋）`chests/village/village_weaponsmith` | 20% |
| 金马掌 | 下界要塞 `chests/nether_bridge` | 15% |
| 金马掌 | 堡垒遗迹 `chests/bastion_treasure` / `bastion_other` / `bastion_bridge` / `bastion_hoglin_stable` | 各 12% |
| 钻石马掌 | 要塞 `chests/stronghold_corridor` / `stronghold_crossing` / `stronghold_library` | 各 12% |
| 钻石马掌 | 远古城市 `chests/ancient_city` / `ancient_city_ice_box` | 各 10% |
| 下界合金马掌 | 堡垒遗迹宝藏室 `chests/bastion_treasure` | 8% |

- 验证（`gradlew runServer` 临时钩子，已验证后删除；每张表 3000 次 `LootTable#getRandomItems`）：
  - `loaded global loot modifiers: 13`，解码警告 0；
  - 实测掉率：地牢 20.7%、铁匠铺 21.2%、下界要塞 14.1%、堡垒宝藏室金 11.6% / 下界合金 7.9%、堡垒其他 11.8~12.2%、要塞三张 ~12%、远古城市 10.1% / 冰窖 9.4%，与设定一致（3000 次抽样误差范围内）。
- 概率是给的默认值，想调就改对应 JSON 里的 `chance`（0~1）。

### 马掌外观与右键直装

- 外观：新增客户端渲染层 `horseshoe/client/HorseshoeLayer.java`。马身上有马掌时，按材质把对应的 64×64 贴图把整只马模型再画一遍；贴图只有四条腿的 UV 区域有像素，其余透明，所以马掌只出现在蹄子上。
  - 挂到原版 `HorseRenderer`：`HorseshoeClientEvents` 订阅 `EntityRenderersEvent.AddLayers`，用 `event.getRenderer(EntityType.HORSE)` 拿到渲染器再 `addLayer`（不需要新 mixin）。
  - 贴图：`assets/all_things_have_spirits/textures/entity/horse/horseshoe_{iron,golden,diamond,netherite}.png`（四张图原样复制）。四张的不透明像素范围都是 `(48,21)-(64,36)`，正好是原版腿 `texOffs(48,21)` 的贴图块，因此会落在四条腿的蹄子上。
- 客户端怎么知道画哪张：给 `AbstractHorse` 加了一个 `SynchedEntityData`（`EntityDataSerializers.ITEM_STACK`，id 用 `SynchedEntityData.defineId` 分配），在 `containerChanged` 与 NBT 读取后写入，所以 GUI 换马掌、右键装马掌、读档都会同步给附近客户端；渲染层读 `HorseshoeCarrier.getSyncedHorseshoe()`（客户端那份容器不同步，不能拿它渲染）。
- 右键直装：`horseshoe/HorseshoeInteraction.java` 订阅 `PlayerInteractEvent.EntityInteract`。
  - 手持任一种马掌右键**自己已驯服**的马 → 直接装进马掌槽（这一下不会上马）；
  - 槽里已经是**同一种**马掌 → 不拦截，交还原版交互，所以拿着马掌也能正常上马（这是修正过的一版：之前只要手上有马掌就一律拦截，导致骑不上去）；
  - 槽里是**别的材质** → 替换，旧的先塞回玩家背包，塞不下就掉在马脚边；
  - 普通模式消耗 1 个，创造模式不消耗；
  - 不是自己的马 / 没驯服 → 动作栏红字提示，不安装（`message.all_things_have_spirits.horseshoe.not_tamed` / `.not_owner`）；
  - 事件在客户端也取消，避免原版把这次右键当成"骑上去"。
- 验证记录：
  - `gradlew runServer` 临时钩子（`debug/DebugHorseshoeEquipTest.java`，已验证后删除）：装下界合金 → 槽内 `netherite_horseshoe`、手上清空、同步值 `netherite_horseshoe`、`armor=4.0 speed=0.2745`；换铁 → `armor=2.0 speed=0.252`、下界合金回到手上；创造模式装钻石 → 手上不减少、换下铁；`saveWithoutId` 后 `HorseshoeItem=all_things_have_spirits:diamond_horseshoe`；清空后 `synced=empty armor=0.0 speed=0.225`。
  - `gradlew runClient` 日志：`AddLayers` 拿到 `HorseRenderer` 并成功 `addLayer`，`horseshoe_iron.png` 在客户端资源管理器里 `present=true`，无异常。
  - `gradlew build` 成功；jar 内含 4 张 `textures/entity/horse/horseshoe_*.png` 与 `HorseshoeLayer.class` / `HorseshoeClientEvents.class` / `HorseshoeInteraction.class`，源码里没有调试输出残留。
  - 上马修正只过了编译与逻辑复核（同材质 → 直接 return 不取消事件；空槽/异材质才拦截），**没做真机右键测试**；
  - **真机肉眼看马掌外观未做**（要进游戏看）；`docs/horseshoe_overlay_layout.png` 是 4 张贴图按同坐标叠在 `horse_brown.png` 上的离屏合成，用来看落点。

## 结构：破败房屋（brokendown_house）

- **自然生成**：`minecraft:plains`（草原）。`structure_set` 随机分布：`spacing = 400`、`separation = 16`、salt `20261116`。
- **7 个变体**：`worldgen/template_pool/brokendown_house/start.json` 里 7 个 `minecraft:single_pool_element`，权重都是 1，指向你用结构方块保存的 `brokendown_house_1` … `_7`；NBT 已复制到 `structures/brokendown_house_1.nbt` … `_7.nbt`，并给里面的箱子补了 `LootTable`（house_6 有 2 只箱子）。
- **结构定义**：`worldgen/structure/brokendown_house.json`，类型 `minecraft:jigsaw`、`size: 1`、`step: surface_structures`、`terrain_adaptation: beard_thin`、按 `WORLD_SURFACE_WG` 贴地。
- **战利品箱**：`LootTable` = `all_things_have_spirits:chests/brokendown_house`；先是你指定的 7 项**独立概率**（每个箱子每项单独判定），后面再追加原版地牢 `minecraft:chests/simple_dungeon` 的 3 个池子：

| 物品 | 概率 | 数量 |
|---|---|---|
| 小麦 `minecraft:wheat` | 75% | 1–4 |
| 小麦种子 `minecraft:wheat_seeds` | 80% | 1–4 |
| 苹果 `minecraft:apple` | 64% | 1–2 |
| 铜锭 `minecraft:copper_ingot` | 37% | 1–3 |
| 线 `minecraft:string` | 58% | 1–4 |
| 狼牙 `all_things_have_spirits:wolf_fang` | 26% | 1 |
| 远古狼牙 `all_things_have_spirits:ancient_wolf_fang` | 7% | 1 |

- 地牢追加的 3 个池子（原样复制自 `simple_dungeon`）：
  - 主物品池：1–3 次，马鞍、金苹果、附魔金苹果、唱片、命名牌、马铠、附魔书；
  - 物资池：1–4 次，铁锭/金锭、面包、小麦、桶、红石、煤、西瓜/南瓜/甜菜种子；
  - 杂物池：3 次，骨头、火药、腐肉、线。

- 测试命令：
  ```
  /place structure all_things_have_spirits:brokendown_house 0 100 0
  /place template all_things_have_spirits:brokendown_house_1 0 100 0
  /locate structure all_things_have_spirits:brokendown_house
  ```
- 已验证（Forge 47.4.29 开发服 + RCON）：
  - 7 个模板（`brokendown_house_1..7`）逐个 `/place template` 成功；8 个箱子（house_6 两个）的 `data get block` 都显示 `LootTable: "all_things_have_spirits:chests/brokendown_house"`；
  - `/place structure` 连续 8 次成功；`loot spawn ... loot all_things_have_spirits:chests/brokendown_house` 成功掉落 14 件（7 项独立奖励 + 地牢池）；
  - 自然生成：正常世界临时把 `spacing` 调成 16 后，`/locate structure` 找到最近实例 `[-480, ~, 304]`（验证后已恢复 400）；超平坦世界因为 `structure_overrides` 只允许原版几个结构集，不会生成自定义结构，属正常现象；
  - 服务端日志无数据包解析错误。

## 验证记录（2026-11-16）

- `gradlew build`：BUILD SUCCESSFUL，产出 `all_things_have_spirits-1.0-SNAPSHOT.jar`；生成的 `build/resources/main/META-INF/mods.toml` 里 `displayName = "万物有灵"`（UTF-8 字节校验通过）。
- `gradlew runClient`：进入原版主菜单；`run/logs/latest.log` 可见 `Setting user: Dev`、`Backend library: LWJGL version 3.3.1`、`HELLO FROM CLIENT SETUP`，无 `missing model` / `FileNotFoundException`，中文 `mods.toml` 不影响启动。

## IDEA 里同步 / 运行

- 不要运行 `.java` 文件（主类没有 `main()`）；用 Gradle 任务：Gradle 工具窗 → **Tasks → forgegradle runs → `runClient`**，或终端 `.\gradlew.bat runClient`。
- 想要绿色三角运行配置：终端执行 `.\gradlew.bat genIntellijRuns`，然后在右上角运行配置下拉里选 `runClient`。
- 同步卡在 `gradle-8.8-bin.zip`：IDEA 用的是它自己的 Gradle user home（本机为 `C:\Users\27065\.mcreator\gradle`），与命令行的 `C:\Users\27065\.gradle` 不同。项目 wrapper 已加 `distributionSha256Sum`（官方校验值），腾讯镜像没有 `.sha256` 文件也不会再中断下载。若仍卡住：`Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle user home` 改为 `C:\Users\27065\.gradle`（已有完整 8.8 缓存和构建依赖），再点 Sync。
- 同步报 `Could not find net.minecraftforge:forge:..._mapped_official_...`（IDEA 有时把它包成 `Project services has been closed`）：说明 IDEA 的 Gradle user home 里还没有 ForgeGradle 生成的 mapped 依赖。先在这个 home 下跑一次构建，再同步：
  ```powershell
  $env:GRADLE_USER_HOME='C:\Users\27065\.mcreator\gradle'
  .\gradlew.bat build --no-build-cache --rerun-tasks
  ```
  生成本机 `...\forge_gradle\minecraft_user_repo\...\forge-1.20.1-47.4.29_mapped_official_1.20.1.jar` 后，IDEA 同步即可通过。



## 宠物床方块（pet_bed）

- 方块 id：all_things_have_spirits:pet_bed，创造标签「万物有灵」可取；合成：上排 白羊毛 + 狼牙 + 白羊毛，下排 3 个任意木板（标签 minecraft:planks）。
- 模型来自 Blockbench 导出（assets/all_things_have_spirits/models/block/pet_bed.json，16×9×16 床形），带 facing 朝向，可朝四个水平方向放置。
- 碰撞体积是**整块 footprint、8/16 格高**（0.5 格，PetBedBlock 里 Block.box(0,0,0,16,8,16)），玩家和宠物都能直接走上去；选中描边仍按模型几何（0→0.5625 高）。
- 贴图 assets/all_things_have_spirits/textures/block/pet_bed.png：原导出图 64×64 里有 2988/4096 个透明像素（未上色区域），已按邻近色自动补全，否则游戏里会露出空洞。
- 方块实体 PetBedBlockEntity（每 2 秒检查一次）保存：绑定宠物的 UUID、主人 UUID、宠物类型/名字、宠物死亡天数。
- 夜晚（Level#isNight）：宠物床在 16 格内、周围 8 格没有敌对生物时，**任何有主人的生物**（实现 net.minecraft.world.entity.OwnableEntity，原版狼/猫/鹦鹉、马/驴/骡/羊驼，以及模组里带主人的生物都算）以 goalSelector 优先级 3、速度 0.55 寻路到床旁边的落脚点，到床边后垫一步站上 0.5 高的床面；**只有真正站在床上**才绑定并休息（站在床边不会绑定）。一张床只能绑一只（canBindTo 只放行本宠）。
- 兼容说明：
  - 绑定与次日复活走 OwnableEntity，不看具体类型；复活时如果是 TamableAnimal 就 setTame/setOwnerUUID，如果是 AbstractHorse 就 setTamed/setOwnerUUID。
  - 狼/猫/鹦鹉这类 TamableAnimal 会坐下休息；马/驴/羊驼不会坐下，就站在床面上过夜（夜里 Goal 占着 MOVE 标记，不会被闲逛带走）。
  - 极少数模组生物虽然实现了 OwnableEntity 但没有公开的主人 setter，这类在第二天复活时主人可能丢失（原版和常见模组生物不受影响）。
  - 没主人（getOwnerUUID() 为 null）的生物不会被绑定；绑定数据存在床的方块实体里，拆床会丢失绑定与复活。
- 宠物死亡：LivingDeathEvent 里按宠物身上记录的床坐标找到床并写入「当天」；第二天（day + 1）方块实体重建这只宠物（同类型、同主人、同名、满血、坐在床面 y+0.5 上），伴随爱心粒子与传送音效，并给主人聊天栏提示。
- 床所在区块必须加载才会触发复活检查（方块实体 ticker 只在加载时运行）；床被拆掉则绑定信息随方块实体一起消失，宠物不会复活。
- 右键床可查看状态：空床 / 已被某只宠物占据。
- 说明：碰撞降为 8/16 后宠物正好坐在床面（y+0.5）上，看起来贴合坐垫；原版寻路不会把有碰撞的矮方块当可走节点，所以 Goal 里做了“床边落脚点 + 垫步上床”的处理。

## 粉色信标方块（pink_beacon）

- 方块 id：all_things_have_spirits:pink_beacon，中文名「粉色信标」/ 英文「Pink Beacon」，创造标签「万物有灵」可取。
- 逻辑完全复用原版信标：PinkBeaconBlock extends BeaconBlock、PinkBeaconBlockEntity extends BeaconBlockEntity，所以金字塔底座检测、范围增益、选择效果的信标界面、NBT 存档都和原版一致。
- 默认光柱是**粉色**：PinkBeaconBlockEntity 重写 getBeamSections()，把「纯白（上方没插染色玻璃）」的光柱段改成 DyeColor.PINK 的颜色 (0.95, 0.55, 0.67)；上方插了其他颜色的染色玻璃时按玻璃颜色走（插白色玻璃也会变粉）。
- 方块实体的 getType() 返回自己的 PINK_BEACON_BE，保证读档后仍是粉色光柱；光柱由 [PinkBeaconRenderer](src/main/java/org/example/java/all_things_have_spirits/client/PinkBeaconRenderer.java)（原版 BeaconRenderer 的子类）绘制，在 PinkBeaconClientEvents 里用 EntityRenderersEvent.RegisterRenderers 注册。
- 模型/贴图：models/block/pink_beacon.json（3 个 cube：玻璃外壳 0→16、黑曜石底座 2,0.1,2→14,3,14、核心 3,3,3→13,14,13），贴图 pink_beacon_glass/obsidian/core.png 取自 No Flesh Within Chest 整合包里的自定义信标模型。
- **外壳与核心用 cutout，不用 translucent**：玻璃贴图只有「全透明 / 不透明」两种像素（65 个不透明、191 个全透明、0 个半透明），核心贴图完全实心。原来的 translucent 层会按距离排序、关深度写入，斜着看时玻璃外壳可能整片糊在粉色核心上，像是「核心的材质在某些角度不显示」。改成 cutout（alpha 测试、不排序、正常写深度）后，玻璃仍然是镂空的，核心在任意角度都在（8 个水平角度实拍：[docs/pink_beacon_core_angles.png](docs/pink_beacon_core_angles.png)）。
- **光柱不再随方块离开视野消失**：1.20.1 的 LevelRenderer 画「离屏方块实体」时仍然会拿 `BlockEntity#getRenderBoundingBox()` 做一次视锥判断，原版信标这个盒子只有方块自己那一格，于是方块本体一移出画面，正上方的光柱就整根不画了。[PinkBeaconBlockEntity](src/main/java/org/example/java/all_things_have_spirits/block/PinkBeaconBlockEntity.java) 把渲染盒子向上拉到整根光柱（+384 格），[PinkBeaconRenderer](src/main/java/org/example/java/all_things_have_spirits/client/PinkBeaconRenderer.java) 再把 `shouldRender` 改成只按球面距离（512 格）剔除，所以只要在 512 格内，方块看不看得见都不影响光柱（实拍：[左=站在光柱旁抬头看、中=两个信标都不在视野里、右=抬头看光柱](docs/pink_beacon_beam_offscreen.png)；粉色柱与原版白柱同高对比：[docs/pink_beacon_beam_compare.png](docs/pink_beacon_beam_compare.png)）。原版信标方块与光柱完全没动。
- 菜单不闪退：原版 BeaconMenu#stillValid 硬编码检查方块是否为 Blocks.BEACON，我们的粉色信标不是同一个方块实例，会导致服务端每 tick 判定菜单失效、界面刚打开就被关。mixin/BeaconMenuMixin 在 stillValid 开头补了一条：位置上是粉色信标且玩家在 8 格内也算有效（原版信标行为不变）。
- 掉落：挖掉掉自身（loot_tables/blocks/pink_beacon.json）。目前没有合成配方，只能创造模式取；要配方告诉我配方表。
- 效果表改动**只发生在粉色信标界面里**：[BeaconScreenSelectionMixin](src/main/java/org/example/java/all_things_have_spirits/mixin/client/BeaconScreenSelectionMixin.java) 在每次重建按钮后，仅当菜单数据带粉色标记时把界面上的「急迫」按钮换成「活力」、「跳跃提升」按钮换成「健壮」，其余（速度、抗性提升、力量、生命恢复）不变。**原版全局 `BEACON_EFFECTS` 表不再被替换，普通信标界面/行为与原版完全一致**（效果表、辅助生命恢复按钮、右下角确定/取消都保持原版）。
- 只对「有主生物」生效：`mixin/BeaconBlockEntityMixin` 在 `applyEffects` 开头拦截粉色信标，改由 `PinkBeaconEffects#applyOwnedMobEffects` 按原版的范围（层数×10+10）、时长（(9+层数×2)×20 秒）和「4 层且主=副则 amplifier+1」规则结算，但只给实现了 `OwnableEntity` 且 `getOwnerUUID() != null` 的 `Mob` 上效果：**玩家、野生/无主生物都不会获得效果**，原版信标仍然只对玩家生效。
- 效果校验放行：原版 `VALID_EFFECTS` 是类初始化时生成的旧集合，不含自定义的活力/健壮；mixin 在 `getValidEffectById` 返回 null 时放行活力/健壮，保证粉色信标的选择与 NBT 读档都不丢效果。
- **满级可选 3 个效果**：[PinkBeaconBlockEntity](src/main/java/org/example/java/all_things_have_spirits/block/PinkBeaconBlockEntity.java) 自己维护 3 个选择槽（NBT 键 PinkBeaconEffect0/1/2，存效果的注册名）。4 层（满级）时：
  - 界面上是**先攒后交**：每点一个效果，2×2 面板就即时填入一格（1→2→3）；选满三个后继续点新效果，按 **1→2→3→1** 的顺序依次替换对应格子；点已选中的效果不做任何事（不会取消选中）；生命恢复固定占左上格、不参与这 3 格轮换。
  - 三个格子只是客户端待确认状态；点原版右下角的**确定（√）**才把 3 个选择一次性发给服务端（[PinkBeaconSelectPacket](src/main/java/org/example/java/all_things_have_spirits/network/PinkBeaconSelectPacket.java)），由服务端重新校验付款/层数/白名单后写入方块实体，并**只扣 1 个付款物品**；点**取消（×）**直接关界面，本次点选全部丢弃。
  - 点选本身**不扣**付款物品；没有付款物品时效果按钮不可点、确定按钮不亮（沿用原版条件）。
- **1~3 层保持原版单选**：此时点选只替换唯一选择，结算时也只取第一个效果。
- **重进游戏选择不丢（修复）**：`PinkBeaconSelectPacket` 提交后由 `PinkBeaconBlockEntity#setSelection` 写入，三条选择变更路径（`setSelection` / `toggleSelection` / `setSingleSelection`）现在都会调用 `setChanged()`。之前确定按钮这条路径没标脏，区块不会被重新序列化，退出重进后 `PinkBeaconEffect0/1/2` 丢失、宠物就没有 buff 了。
- **界面初始显示已保存的选择（修复）**：菜单 data slot 比界面 `init` 晚同步，`BeaconScreenSelectionMixin` 现在在 `containerTick`/`updateButtons` 里懒初始化 `pending`，data 一到就把服务端保存的 3 个效果填回 2×2 面板；否则每次打开 3 格都是空的，用户重新点选后「确定」还会覆盖原来的选择。
- **数据同步**：菜单的 3 个 data slot 结构不变（客户端 `SimpleContainerData(3)`）：slot 0 = 底座层数，slot 1 = 标记位 `0x8000_0000` + 前两个效果的 15 位 id（`0x7FFF` 表示空），slot 2 = 第三个效果 id（-1 表示空）。原版信标数据永远不含标记位（**注意原版「未选主效果」时 slot 1 = -1，最高位也是 1，所以判定里显式排除了 -1**，否则原版界面会被误认成粉色信标），原版界面逻辑不受影响；[BeaconBlockEntityAccessor](src/main/java/org/example/java/all_things_have_spirits/mixin/BeaconBlockEntityAccessor.java) / [BeaconMenuAccessor](src/main/java/org/example/java/all_things_have_spirits/mixin/BeaconMenuAccessor.java) 负责读取原版私有字段。
- **界面反馈（2×2 图标面板 + 即时填充）**：[BeaconScreenSelectionMixin](src/main/java/org/example/java/all_things_have_spirits/mixin/client/BeaconScreenSelectionMixin.java) 把原版「辅助效果」区改成 2×2 图标格：左上格固定显示生命恢复（满级自动附带、不占名额），其余 3 格显示本次待确认的 3 个效果；已填入的格子用原版按钮的**蓝色选中帧**（beacon.png 的 u=22,v=219）叠 18×18 效果图标，鼠标悬停的格子换成**原版悬停帧**（u=66,v=219，就是原版辅助效果按钮上那圈蓝紫色高亮），并在光标旁弹出效果名称浮窗（空格不弹）；空格子贴用户提供的 22×22 灰色按钮材质 `textures/gui/pink_beacon_cell_empty.png`（按 22×22 原尺寸 1:1 绘制）。悬停高亮与名称浮窗都只在粉色信标 4 层出现，普通信标不画（截图：[左=悬停生命恢复格、右=填满 3 个后悬停抗性提升格](docs/pink_beacon_panel_hover.png)）。点左侧效果按钮时通过 [BeaconPowerButtonMixin](src/main/java/org/example/java/all_things_have_spirits/mixin/client/BeaconPowerButtonMixin.java) 把效果塞进面板并立即重绘（1→2→3 填充，满 3 个后 1→2→3 替换），原版右下角**确定/取消按钮保持可见**（[BeaconConfirmButtonMixin](src/main/java/org/example/java/all_things_have_spirits/mixin/client/BeaconConfirmButtonMixin.java) 把确定改成发送 3 选择包后再关界面）。只对粉色信标隐藏辅助区里无意义的生命恢复按钮 (144,47) 和升级按钮 (168,47)；**普通信标的界面完全保持原版**（对比图：[左=普通信标，右=粉色信标](docs/beacon_vanilla_vs_pink.png)）。面板只在 4 层（满级）显示，1~3 层与原版单选一致。效果截图：[点满 3 个（面板即时填充）](docs/pink_beacon_panel_filled.png)、[刚打开、还没点选](docs/pink_beacon_panel_empty.png)、[满 3 个后再点「活力」替换第 1 格](docs/pink_beacon_panel_replaced.png)。
- **跟随宠物走丢时传送到信标旁**：[FollowOwnerGoalMixin](src/main/java/org/example/java/all_things_have_spirits/mixin/FollowOwnerGoalMixin.java) 在原版 `FollowOwnerGoal#teleportToOwner`（「离主人太远 → 把宠物传送到主人身边」）开头调用 [PetRecall](src/main/java/org/example/java/all_things_have_spirits/pet/PetRecall.java)：主人（或宠物）附近有粉色信标时，把宠物直接传送到信标旁（信标正上方优先，其次紧邻四格，带传送粒子和末影人音效），并取消原版那次传送；找不到信标就完全走原版逻辑。
  - 只在「跟随模式」生效：有主人、**没有坐下**的 `TamableAnimal`，且主人与宠物同维度；宠物已在信标 8 格内、或半径内没有粉色信标时不做任何事。
  - 搜索半径默认 32 格（y 方向 ±16 格），可关配置项 `pinkBeaconPetRecall`（默认 true）、调 `pinkBeaconPetRecallRadius`（8~128）；信标位置缓存 40 tick（空结果 100 tick）刷新，不逐个扫未加载区块。


- 休息粒子：宠物在床上休息时（已绑定的宠物站在床面且已坐下；马/羊驼等非驯服类有主生物只要站在床面即可），宠物头顶每 10 tick 冒出一个自定义粒子 `all_things_have_spirits:sleep`，纹理取自 `textures/particle/sleep.png`（16×16 睡眠图案，由 `particles/sleep.json` 定义）。

- 绑定是终身的：宠物只会使用它绑定的那张床，附近其它空床不会把它抢走；**只有拆掉这张床**，它才会重新找床。旧存档里若出现「宠物已经睡到新床、旧床仍显示占用」，宠物加载后旧床会在 2 秒内自动释放成空床。

## 小鸡喂食器方块（chicken_feeder）

- 方块 id：all_things_have_spirits:chicken_feeder，中文名「小鸡喂食器」/ 英文「Chicken Feeder」，创造标签「万物有灵」可取。**没有合成配方**（配方表未指定），只能创造模式获取。
- 模型来自 Blockbench 导出（models/block/chicken_feeder.json，9 个 cube，边界 x/z 5→12、y 0→16），贴图 textures/block/chicken_feeder.png（32×32，原图直接使用）。
- 形状/碰撞：Block.box(5, 0, 5, 12, 16, 12)，即 7/16×1×7/16 的柱子；选中描边与模型几何一致，走旁边不会被整格挡住。
- 使用方式：**右键放入种子才喂**。手里拿原版鸡能吃的种子（小麦/西瓜/南瓜/甜菜根种子）右键即可存入，**一次右键最多放满一层 16 个**（受剩余容量限制）；只接受同一种种子，换别的种子提示「里面已经装了别的种子」，装满提示「喂食器已经装满了」。
- 取出种子：**潜行（蹲下）+ 空手右键**一次性把罐内种子全部取到背包，放不下的会掉在玩家脚下，罐内层数同步归零；潜行时手里拿着种子仍然是放入。
- 容量与显示：**每 16 个种子在玻璃罐里多叠一层种子模型，最多 8 层 = 128 个**；层数 = floor(数量/16)，所以 1~15 个看不到层、16 个起显示第 1 层，喂食消耗掉后层数同步下降。层数存在方块状态 `seeds`（0~8）里，由方块实体在存/喂/读档时同步。
- 层模型：`models/block/chicken_feeder_1.json`…`_8.json` 都是完整模型（9 个木质部件 + k 个 4×1×4 扁平种子，种子位于 x/z 6.5→10.5，从罐底 y=5 起每层 1 单位厚，8 层到 y=13），贴图 `textures/block/chicken_feeder_seeds.png`（16×16 小麦种子像素图）；`blockstates/chicken_feeder.json` 用 `variants`，按 `seeds=0`…`seeds=8` 直接指向对应完整模型（**不要用 multipart 的 `when` 数组**，MC 的 blockstate 解析器不支持数组值，会导致整个方块变成紫黑缺失模型）。
- 贴图约定：`chicken_feeder_seeds.png` 是 4×4 小麦种子方阵（每层画 16 粒，语义等于 16 个种子），种子方块顶/底面 UV `[0,0,16,16]`、四侧 UV `[0,0,16,4]`（取顶部 16×4 条带，像素比 1:1，不会拉成"土豆"）；罐子 6 个 UV 窗口内部必须全透明，不能有斜线/杂点，否则会显示成玻璃上的线条。
- 透明玻璃罐：原贴图只有全透明(alpha=0)与不透明像素，客户端 `ChickenFeederClientEvents` 把方块注册成 `RenderType.cutout()`，全透明像素被丢弃、不写深度，透过玻璃能看到罐里的种子层（若用默认 solid 会变成灰白实心块）。
- 空手右键显示当前剩余种子数量；其他物品右键不拦截（PASS），不会误触。
- 自动喂食：方块实体每 20 tick（1 秒）检查一次，每次最多喂 3 只。只有**喂食器中心 1 格半径内**（方块 AABB 外扩 1 格，3×3×3）且**面朝喂食器**（水平视线与「鸡 → 喂食器」中心夹角 ≤ 60°）的鸡才会吃：
  - 成年鸡：必须**不在繁殖冷却**（`getAge() == 0`，且没有在恋爱中）才吃，吃后进入繁殖状态（setInLove，等同玩家喂种子）；刚繁殖完 5 分钟内的成年鸡不会被喂。
  - 幼年鸡：成长进度一次 +200 tick（10 秒），同一只小鸡 **30 秒（600 tick）内最多吃一次**；冷却时间记在鸡实体的持久化 NBT（`AtsFeederLastFed`）里，跨存档、换喂食器都有效。
  - 背对或离得太远的鸡不消耗种子、也不写冷却；每喂一只消耗 1 个种子，伴随爱心粒子和 GENERIC_EAT 音效；种子耗尽后停止。
- 漏斗兼容：方块实体注册了 Forge `IItemHandler` 能力（`ChickenFeederItemHandler`，单槽），漏斗可以从上方/侧面/下方把种子送进喂食器，也可以把喂食器里的种子抽走；只搬原版鸡能吃的种子且必须与罐内种类一致，总容量仍是 128，单次搬运上限 64。漏斗存/取种子时同样会同步层数模型。
- 储存在方块实体里（NBT 键 Seeds / TickCounter），拆掉方块时把没喂完的种子原样掉出来（playerWillDestroy 里 popResource）。
- 掉落：挖掉掉自身（loot_tables/blocks/chicken_feeder.json）。

## 酿造：健壮药水

| 药水 | 效果 | 酿造方式 |
| --- | --- | --- |
| 健壮药水 `all_things_have_spirits:robust` | 健壮 I，3:00（3600 tick） | 粗制的药水 + 狼牙 |
| 长效健壮药水 `all_things_have_spirits:long_robust` | 健壮 I，8:00（9600 tick） | 健壮药水 + 红石粉 |
| 强化健壮药水 `all_things_have_spirits:strong_robust` | 健壮 II，1:30（1800 tick） | 健壮药水 + 荧石粉 |

- **喷溅型 / 滞留型 / 药箭全部沿用原版规则，不需要额外配方**：药水 + 火药 → 喷溅型、喷溅型 + 龙息 → 滞留型、滞留药水 + 8 支箭 → 8 支对应药箭，三档自动都有（原版容器配方和 `crafting_special_tippedarrow` 对任意注册药水生效）。普通/喷溅/滞留三种粗制药水也都能酿出基础健壮药水，酿完保留原容器。
- **不做「长效 + 强化」组合**：和原版一样，`健壮 → 红石` 或 `健壮 → 荧石` 二选一；强化版再加红石、长效版再加荧石都不会酿出东西。
- 判定方式：狼牙那条要求输入是药水物品且药水正好是 `Potions.AWKWARD`，材料必须是被 `all_things_have_spirits:wolf_fang` 物品标签命中的狼牙；升级线的输入必须正好是健壮药水，材料分别是红石粉 / 荧石粉。水瓶、其他药水、其他材料都不会匹配。
- 实现：[RobustBrewingRecipe](src/main/java/org/example/java/all_things_have_spirits/brewing/RobustBrewingRecipe.java)（狼牙）与 [PotionUpgradeRecipe](src/main/java/org/example/java/all_things_have_spirits/brewing/PotionUpgradeRecipe.java)（长效/强化，通用「药水 + 材料 → 药水」，保留普通/喷溅/滞留容器）都实现 Forge 的 `IBrewingRecipe`，在 [All_things_have_spirits](src/main/java/org/example/java/all_things_have_spirits/All_things_have_spirits.java) 的 `commonSetup` 里用 `BrewingRecipeRegistry.addRecipe(...)` 注册；没改原版酿造台逻辑，所以漏斗/自动酿造也照常工作。
- 名称键 `item.minecraft.potion.effect.<name>`（喷溅/滞留/药箭分别是 `item.minecraft.splash_potion.effect.<name>` / `lingering_potion` / `tipped_arrow`；`<name>` = `robust` / `long_robust` / `strong_robust`），中英语言文件都已配好；药水只是注册表条目，**没有新增物品/模型**。创造模式里普通/喷溅/滞留在「食物与饮品」页、药箭在「战斗」页，由原版按药水注册表自动列出，我们的三档会和原版药水、药箭排在一起。
- 粗制的药水本身要按原版酿（水瓶 + 下界疣），工作台不做药水。

## 状态效果：健壮 / 活力

| 效果 | id | 每级效果 | I 级 | II 级 |
| --- | --- | --- | --- | --- |
| 健壮 | `all_things_have_spirits:robust` | 造成的全部伤害 +10% | ×1.1 | ×1.2 |
| 活力 | `all_things_have_spirits:vitality` | 生命上限 +20% | 20 → 24 | 20 → 28 |

- 两个都是增益效果，图标分别是 `textures/mob_effect/robust.png`、`textures/mob_effect/vitality.png`（16×16）。
- 健壮在 `LivingHurtEvent` 里乘算，只影响该生物**造成**的伤害（箭按发射者算），摔落/火焰/虚空没有攻击者来源，不受影响。
- 活力用 `Attributes.MAX_HEALTH` 的 `MULTIPLY_TOTAL` 修饰符（UUID `b3f1f0f2-…`），效果结束后生命上限自动回落。
- 名称与描述键：`effect.all_things_have_spirits.robust` / `.description`、`effect.all_things_have_spirits.vitality` / `.description`（描述供 JEI/JEED 一类提示类 mod 读取）。
- 获得方式：`/effect give @s all_things_have_spirits:robust 30 1`、`/effect give @s all_things_have_spirits:vitality 30 1`。

## 物品：驯契印（taming_contract_seal）

- 物品 id：`all_things_have_spirits:taming_contract_seal`，中文名「驯契印」/ 英文「Taming Contract Seal」，创造标签「万物有灵」可取；**稀有品质（RARE，蓝色物品名）**，单组最多 16 个；有序合成：4 个金锭在上/左/右/下，中心 1 个红石块（`recipes/taming_contract_seal.json`）。
- 使用：手持右键**当前生命值严格低于自己**的生物（`target.getHealth() < player.getHealth()`），有 **50%** 概率驯服；成功或失败都消耗 1 个（创造模式不消耗）。
- 以下情况**不消耗**、只弹提示并把交互交还原版：目标已被契印驯服、目标是 boss、目标是别人的原版宠物、目标生命值 ≥ 你。
- boss 判定：`forge:bosses` 实体标签（末影龙、凋灵）+ 类兜底（`EnderDragon` / `WitherBoss` / `Warden` / `ElderGuardian`），所以监守者、远古守卫者也免疫。
- 驯服后写「主人标签」：实体持久化 NBT `AtsSealTamed=true` + `AtsSealOwner`（主人 UUID），并打上 `/tag` 可见的 `ats_sealed`，同时 `setPersistenceRequired()`，不会因距离过远被刷掉。
- **Jade / WAILA 面板会显示「主人：<名字>」**：已驯契的生物通过 common mixin [MobOwnableEntityMixin](src/main/java/org/example/java/all_things_have_spirits/mixin/MobOwnableEntityMixin.java) 让 `Mob` 实现 `OwnableEntity`，`getOwnerUUID()` 返回 `AtsSealOwner`。Jade 的 `AnimalOwnerProvider` 正是对 `instanceof OwnableEntity` 取 owner 来显示「主人：X」，所以僵尸、掠夺者这些非原版可驯服生物也能像狼一样显示主人；未驯契生物返回 null，原版与其它 mod 表现不变。马/驴/骡还要额外同步写原版 `AbstractHorse` 的驯服数据（否则被它自己的 `getOwnerUUID()` 覆盖，而且上马会被甩下）。只检查 `TamableAnimal` 的信息类 mod 仍然只会为原版宠物显示主人。
- **被驯服的生物之间不会互相攻击**：选目标（`SealedMobData.isAttackable`）、目标变更（`LivingChangeTargetEvent`）、实际伤害（`LivingAttackEvent`）三层都拦；范围包含驯契生物与**原版驯服的宠物**（`TamableAnimal#isTame`、`AbstractHorse#isTamed`），弓箭/爆炸按 `DamageSource#getEntity()` 找到发射者也算。驯服成功的瞬间会清空 32 格内正锁定它的友军目标（`clearFriendlyTargets`）。玩家仍可伤害自己的宠物；宠物对未驯服生物的攻击与护主/协战不受影响；火蔓延、摔落、虚空这类没有攻击者的环境伤害不处理。
- **被打的生物会还手**：原版掠夺者/卫道士的 `HurtByTargetGoal` 把同阵营伤害放进忽略名单，被驯契卫道士攻击时不会重新锁定；`TamingContractSealEvents#onVictimHurt` 在 `LivingHurtEvent` 里直接把攻击者设为受害者的目标，所以被驯服生物打到的怪物都会立刻反击（箭/投掷物按发射者算）。
- **主人 UUID 会同步到客户端**：服务端权威数据仍是持久化 NBT `AtsSealOwner`；[SealedMobData](src/main/java/org/example/java/all_things_have_spirits/ai/seal/SealedMobData.java) 的 `setOwner` 与 `PlayerEvent.StartTracking`（登录 / 重登 / 重新进入视野 / 读档）通过 [SealOwnerNetwork](src/main/java/org/example/java/all_things_have_spirits/network/SealOwnerNetwork.java) 的 S2C 数据包把主人 UUID 发给客户端，客户端按实体 id 缓存，`MobOwnableEntityMixin#getOwnerUUID()` 在客户端回退读这份缓存，因此好感度放大镜（客户端按 `OwnableEntity#getOwnerUUID()` 判断是不是自己的生物）对驯契生物也能显示好感等级。马/驴/骡的 `getOwnerUUID()` 读私有字段，由 `AbstractHorseOwnerSyncMixin` 回退到同一份缓存。**注意：不要再用 `SynchedEntityData.defineId` 给 `Mob` 新增实体数据字段来同步**——1.20.1 的实体数据 id 按类继承链连续分配，子类 id 在类初始化时已固定，构造期补字段会撞上子类占用的 id（`Duplicate id value for 16!`），导致所有生物无法生成。
- **不接管 AI**：只往 `targetSelector` 补 3 个「选目标」Goal、往 `goalSelector` 补 1 个跟随 Goal，攻击、寻路、逃跑仍然由生物原本的 AI 执行，僵尸/骷髅/苦力怕/狼等原有行为不变：
  - 优先级 1 护主：主人被攻击（`owner.getLastHurtByMob()`）且攻击者在 32 格内 → 把攻击者设为目标；若主人还没受伤，则在 32 格内找「已经把目标锁定成主人」的 Mob 迎上去；
  - 优先级 2 协战：主人攻击了谁（`owner.getLastHurtMob()`）→ 把那个生物设为目标；
  - 优先级 3 主动索敌：16 格内最近的 `Enemy`（没有主人标签的敌对生物）。
  - **坚守者（Warden）例外**：`install` 会先清空它的原版 `targetSelector`（怒气/感知玩家那套自己索敌），**不装主动索敌**；只装护主、协战和优先级 0 的 `SealedRetaliateGoal`（被别的生物打时还手）。它的目标不在 `Mob#target` 字段，而在 Brain 的 `ATTACK_TARGET` 记忆里，原版怒气/振动索敌也不触发 `LivingChangeTargetEvent`，所以 `WardenMixin` 在 `Warden#canTargetEntity` 入口把已驯契坚守者允许的目标收窄为「打它的生物 / 主人正在打的目标 / 正在攻击主人的生物」，其余（包括主人和其他驯契生物）一律拒绝；写目标时 `SealedWardenTargeting` 直接写 Brain 记忆并加怒气。所以被驯服的坚守者只会打「你打的目标」「正在/已经打你的生物」，自己不会主动锁定谁。
- **会跟随主人**：优先级 5 的 `SealedFollowOwnerGoal` 只做移动——空闲（`getTarget() == null`）且主人同维度在线时，10 格外开始跟、4 格内停下、32 格外直接传送到主人身边（找两格空气落脚）；战斗时自动让位给上面 3 个目标 Goal。地面生物走寻路，飞行生物（凋零/恶魂）直接给 `FlyingMoveControl` 下目标点；末影龙不装跟随（移动由末地战斗相位驱动）。老存档下次加载、戒指放出后由 `EntityJoinLevelEvent` 自动补装。
- 永不攻击主人、也永不攻击任何驯契生物（含其他玩家的）：`Mob#setTarget` 走 Forge 的 `LivingChangeTargetEvent` 取消，另用 `LivingAttackEvent` 再兜一层，防止已锁定的攻击落到主人身上。除坚守者额外的 `WardenMixin` 外，目标拦截全部是 Forge 事件，**没有 capability**。
- 主人按 UUID 从服务器玩家列表查（`PlayerList#getPlayer`），跨维度也能找到；主人不在线时宠物仍会主动打敌对生物，护主/协战暂停。
- 读档 / 区块重新加载时由 `EntityJoinLevelEvent` 幂等补装 AI 并保持不消失。
- 已知限制：猪灵 / 猪灵蛮兵是 **Brain 驱动**，已由 [SealedBrainTargeting](src/main/java/org/example/java/all_things_have_spirits/ai/seal/SealedBrainTargeting.java) 把目标同步到 Brain 的 `ATTACK_TARGET` + `ANGRY_AT` 并激活 FIGHT，能主动索敌；疣猪兽 / 僵尸疣猪兽等其它 Brain 生物仍由原版 brain 决定（坚守者由 `WardenMixin` 单独收窄）；牛/羊/猪等没有攻击 AI 的生物只能获得标签与保护，不会主动打人；**昵称/坐下/骑乘/释放/治疗/召回都没有做**（跟随已支持，末影龙除外），本道具只负责「认主 + 战斗关系 + 跟随」。
- 手动验证：
  1. `/give @s all_things_have_spirits:taming_contract_seal 16`；
  2. 先把一只僵尸打到半血（或用 `/effect give @s all_things_have_spirits:vitality 30 1` 抬高自己血量），反复右键直到驯服；
  3. 打它 / 让它打你 → 它不会还手；你打另一只僵尸 → 它会过来帮忙；周围刷出敌对生物 → 它会主动去打；
  4. 对末影龙/凋灵右键 → 提示 boss 无效；对野生狼（生命值低于你）右键 → 成功后它同时被原版 `TamableAnimal#setTame` 认主，可以喂骨头/坐下。
  5. 用 Jade（或任何读取 `OwnableEntity` 的面板）指向已驯契生物 → 会多出「主人：<你的名字>」一行；未驯契的同类生物没有这一行。重新登录/重载区块后再看，仍然显示。
  6. 驯服两只僵尸/掠夺者放在一起 → 互不造成伤害也不再互相锁定（可用 `/data get entity @e[type=minecraft:zombie,limit=1] Health` 观察）；先让 A 打 B、再给 B 用印 → A 立刻停手；自己的驯契宠物与原版驯服狼之间也不会互殴。
  7. 驯契卫道士打掠夺者 → 掠夺者会立刻转身还击；手持好感度放大镜对准驯契卫道士/僵尸/马 → 准心旁出现好感等级心形（0 级为空心心），用梳子梳或让它击杀生物后等级上升。
  8. 回归检查：`/summon minecraft:chicken ~ ~ ~` 能正常生成——曾经用 `SynchedEntityData` 新字段同步主人 UUID，撞了子类实体数据 id（`Duplicate id value for 16!`），所有生物都无法生成；本道具不要再往 `Mob` 加实体数据。
- 实现：[TamingContractSealItem](src/main/java/org/example/java/all_things_have_spirits/item/TamingContractSealItem.java)（交互与 50% 判定）、[TamingContractSealEvents](src/main/java/org/example/java/all_things_have_spirits/event/TamingContractSealEvents.java)（右键 / 禁止锁主 / 读档补装）、[SealedMobData](src/main/java/org/example/java/all_things_have_spirits/ai/seal/SealedMobData.java)（NBT 与判定）、[SealedMobGoals](src/main/java/org/example/java/all_things_have_spirits/ai/seal/SealedMobGoals.java) 与三个 Goal。
## 物品：镇王印（king_seal）

- 物品 id：`all_things_have_spirits:king_seal`，中文名「镇王印」/ 英文「Sovereign Seal」，创造标签「万物有灵」可取；**史诗品质（EPIC，紫色物品名）**，单组最多 16 个；有序合成（`recipes/king_seal.json`）：上排 3 个下界合金碎片、中排左右各 1 个下界合金碎片、中心驯契印、下排左右各 1 个龙息、下排中间 1 个下界之星。
- 与驯契印共用同一套主人数据（`AtsSealOwner` / `AtsSealTamed`）与全部后续行为：护主、协战、主动索敌、跟随主人、禁止攻击主人和任何驯契生物、被打的怪物强制还手、Jade 显示主人、好感度放大镜可看。
- **被驯服的凋零不再乱射凋零头**：原版 `customServerAiStep` 在 NORMAL/HARD 会朝自身周围随机发射「空闲凋零头」（看起来像没有仇恨也打玩家），`WitherBossSkullMixin` 的 `@Redirect` 在被驯服时整段跳过；定向凋零头由 `@Inject` 拦截，只对 `SealedMobData.isAttackable` 的合法目标发射，绝不朝主人/友军发射。未驯服凋零行为不变。
- **普通生物**：生命值低于你，**或**低于自身最大生命值的 30%（两者满足其一即可），成功率 **100%**。
- **boss**（`forge:bosses` 标签 + 末影龙 / 凋灵 / 监守者 / 远古守卫者兜底）：仍然只要求生命值低于你，成功率 **75%**，不再免疫。
- **被驯服的 boss 不显示 boss 血条**：
  - 凋灵：`WitherBossAccessor` 取到实体自己的 `ServerBossEvent`，`setVisible(false)` 会移除当前追踪者的血条，之后 `addPlayer` 因 `visible=false` 不再发包；重载/重新登录由 `EntityJoinLevelEvent` 补隐藏。
  - 末影龙：血条挂在 `EndDragonFight` 上且 `tick()` 每 tick 都会 `setVisible(!dragonKilled)`，所以用 `EndDragonFightMixin` 的 `@ModifyArg` 只把那次调用的参数压成 `false`，避免每 tick 的 add/remove 抖动；龙死后战斗刷出的新龙（`dragonUUID` 变化、未驯契）会恢复显示。
- 实现：[SealPolicy](src/main/java/org/example/java/all_things_have_spirits/ai/seal/SealPolicy.java)（成功率与 30% 条件）、[TamingContractSealItem](src/main/java/org/example/java/all_things_have_spirits/item/TamingContractSealItem.java)（按策略实例化的交互）、[SealedBossBars](src/main/java/org/example/java/all_things_have_spirits/ai/seal/SealedBossBars.java)、[WitherBossAccessor](src/main/java/org/example/java/all_things_have_spirits/mixin/WitherBossAccessor.java)、[EndDragonFightMixin](src/main/java/org/example/java/all_things_have_spirits/mixin/EndDragonFightMixin.java)。
- 手动验证：
  1. 创造模式取出镇王印，右键一只满血僵尸/鸡 → 生命值不低于你也不低于 30% 时提示「生命值过高」、不消耗；打掉到 30% 以下（或先把自己的血量降到它之上）→ 一次成功。
  2. `/summon minecraft:wither ~ ~ ~`，把凋灵打到生命值低于你 → 右键多次约 3/4 成功；成功后血条立刻消失，重新登录/重载区块后仍不显示；用 Jade 指向它显示主人。
  3. 进末地或 `/summon minecraft:ender_dragon ~ ~ ~`，打到低于你生命值后右键驯服 → 末影龙血条消失；确认它不再对你造成伤害。
  4. 驯契印行为不变：对 boss 仍提示「过于强大」；50% 概率仍生效。
- 已知限制：末影龙被驯服不会停止末影龙战斗流程（水晶/阶段照常），但它伤害主人会被 `LivingAttackEvent` 拦下；监守者等 brain 驱动生物仍按原版 brain 行动；modded boss 若使用自定义血条不会被隐藏；没有解除驯服/释放功能，血条隐藏是单向的。

## 宠物击杀与成就进度

- 被驯服生物（驯契印 / 镇王印、原版驯服的狼 / 猫 / 马、Goety 友好原生仆从、继承主人的召唤物）击杀怪物时，这次击杀的 `player_killed_entity` 判据会补发给在线主人：**怪物猎人**（`minecraft:adventure/kill_a_mob`）、**怪物猎人·全部**（`kill_all_mobs`）以及其它使用同一判据的成就正常完成，不再需要主人补最后一刀。
- **只补成就**：`Stats.ENTITY_KILLED`、计分板、经验、掉落表（`killed_by_player` 条件）都不变。原因：原版只要主人在最近一段时间内打过目标，就会通过 `getKillCredit()` 自己记一次击杀信用，这里再记会双倍；而给宠物农场开放「玩家击杀」掉落属于超出成就修复的玩法改动。
- 主人离线不补（无法写离线进度）；宠物击杀玩家不补；其它模组取消 `LivingDeathEvent` 时不补。触发本身幂等：同一击杀多只宠物补刀、主人刚打过目标，都不会重复发奖。
- 实现：[PetKillCreditEvents](src/main/java/org/example/java/all_things_have_spirits/event/PetKillCreditEvents.java)（`LivingDeathEvent`，`LOWEST`：让取消死亡的模组先处理）与 [PetOwnership](src/main/java/org/example/java/all_things_have_spirits/ai/seal/PetOwnership.java)（原生 Goety 实体以 Goety 归属为唯一权威、只认友好且能解析到具体玩家的主人，敌对标志的仆从不记；其余按原版 `TamableAnimal` / `AbstractHorse` / `OwnableEntity` &gt; 驯契印标签解析。虚空蠕虫肢节这类非 `Mob` 的封印实体也覆盖）。不改 `TamingOwnership` 的驯服交互语义。
- 已知限制：第三方宠物若只用私有字段存主人、不实现 `OwnableEntity` 且不是封印/Goety 仆从，本模组无法推断其主人，不会补成就。

## 物品：万灵归藏戒（all_souls_ring）

- 物品 id：`all_things_have_spirits:all_souls_ring`，中文名「万灵归藏戒」/ 英文「All Souls Ring」，创造标签「万物有灵」可取；**没有合成配方**，单组最多 1 个。
- 左键收容「主人是自己」的宠物或仆从，支持：
  - 原版已驯服宠物与马：`TamableAnimal#isTame()` / `AbstractHorse#isTamed()`；
  - 驯契印/镇王印产生的封印生物：按 `AtsSealOwner` 判断主人；
  - 诡厄巫法原生 `IOwned` 生物（含 `IServant` 仆从、黑狼和吸血蝙蝠等）：与奥术方匣一致，直接或经有效主人链属于本人即可，**不因战斗用的 `isHostile` 标志拒绝**，也不需要再次使用驯服印。标准 `OwnableEntity` 的有主生物也受支持。
- 最多存 **10** 只，每条记录保存完整实体 NBT；不能收走别人的宠物。无主、归属冲突或无法确认主人时不允许收纳（无主野怪照常按左键攻击）。
- 左键入口与奥术方匣相同，走物品的 `onLeftClickEntity`；服务端权威判定，收纳成功会取消这次攻击，不造成伤害。
- Goety 生物保留原生主人、类型、UUID、名称、装备、年龄、指令与寿命。收纳采用非销毁式移除，避免召唤型父仆从触发消失逻辑并改写在世界中的子仆从归属；显式保存原生 `isHostile` 状态，避免已驯服的敌怪型生物放出后重新敌对。放出时在原生读档结束后恢复记录中的血量，避免黑狼升级 setter 自动回满血。
- **末影龙不可收容**：它与 `EndDragonFight` 的战斗状态绑定。死亡或带乘客的目标也不可收容；空间不足、类型缺失或插入失败时，记录仍留在戒指里。
- 放出：右键放出轮盘里选中的一只，长按右键每 0.2 秒依次全部放出。放出走完整 NBT 恢复，转交戒指不会转移生物主人；原生 Goety 生物不会被强加封印或额外跟随 AI。
- 实现：`AllSoulsRingItem`（物品左键收纳、放出与轮盘读写）与 `AllSoulsRingEvents`（长按全部放出、每秒恢复与退出清理）。

## 物品：乘骑选择器（mount_selector）

- 物品 id：`all_things_have_spirits:mount_selector`，中文名「乘骑选择器」/ 英文「Mount Selector」，创造标签「万物有灵」可取；**没有合成配方**，单组最多 1 个，**不消耗、可重复使用**。图标是项目自带的 16×16 贴图 `textures/item/mount_selector.png`。
- 用法（右键自己的驯服生物）：
  1. 第一次右键 = 选中「骑手」，动作栏提示已选中的生物名；选中状态存在**服务端玩家持久数据**（`AtsMountRider` / `AtsMountRiderName` / `AtsMountRiderId` / `AtsMountRiderDim`），换手、换物品、重进都不会丢，物品提示里也会显示当前骑手。
  2. 再右键第二只自己的驯服生物 = 让第一只骑到第二只身上；成功后清空选择，播放马鞍音效 + 爱心粒子。
  3. 右键这对组合里的**任意一只** = 把骑手放下来（解除）。
  4. 再右键当前已选中的骑手 = 取消选中。
  5. **shift+右键**任意一只自己的已驯服生物 = 玩家直接骑上去（当乘客，跟着生物自己走）；再按 shift 下马。
- 规则：
  - 两只都必须是**点击者自己驯服**的生物：封印生物按 `AtsSealOwner`，原版宠物按 `TamableAnimal#isTame()` / `AbstractHorse#isTamed()`；野生或别人的宠物提示「只能对自己驯服的生物使用」。
  - **末影龙不能参与乘骑**（骑手和坐骑都不行），提示「末影龙不能参与乘骑」。
  - 两只必须在**同一维度**、相距 **不超过 16 格**，否则提示「两只生物相距太远（超过 16 格）」；选中的生物死亡/卸载/换维度时会自动清空并提示重新选择。
  - 骑手已经在骑别的生物时提示「它已经在骑乘别的生物了」，不会强行改骑；原版默认座位只有 1 个，`startRiding` 失败时提示「它无法骑到 X 身上」。
  - 选中的骑手死亡 / 卸载 / 换维度时会**清空选择并只在聊天栏提示**，不会把当前点击的生物悄悄改成新骑手（旧版本就是这里导致「第二只变成骑手」的 bug）。
  - 移动完全交给坐骑：被骑的骑手跳过跟随寻路（`SealedFollowOwnerGoal` 的 `canUse`/`canContinueToUse` 检查 `isPassenger()`），下坐骑后自动恢复跟随。
- **玩家骑乘（shift+右键）**：shift+右键点到的已驯服生物时，玩家 `startRiding(mob, true)` 成为乘客，`AtsPlayerRiding` 持久标记用于 shift 下马兜底（原版只对马/船这类 Vehicle 保证 STOP_RIDING）；玩家已在骑乘、目标已有乘客、目标不是自己的生物时分别提示。普通生物没有座位偏移，`PlayerRidePositionMixin` 把玩家放到生物顶部（马/猪/船等有原生偏移的不受影响）。骑乘期间 `SealedFollowOwnerGoal` 跳过跟随（主人就在它背上，否则距离永远 0、生物原地不动），移动交给生物自己的闲逛 AI。
- 实现：`item/MountSelectorItem.java`（选择/骑乘/解除/取消/归属与距离校验）、`event/MountSelectorEvents.java`（在 `PlayerInteractEvent.EntityInteract` 里抢先处理并取消原版交互，避免被狼/猫/马的原版 mobInteract 吞掉）、主类注册与创造标签、`ai/seal/SealedFollowOwnerGoal.java` 的骑乘让位；渲染沿用原版乘客渲染，不额外写 renderer。
- 已知限制：两只体型差异很大时可能有穿模/遮挡（原版乘客渲染的固有表现）；骑乘期间其他原版 AI 目标仍会 tick，但被骑的骑手不会自己移动。
- 验证记录：`gradlew build --offline` 通过；专用服务端 RCON 冒烟确认物品可召唤（显示名「Mount Selector」）；临时 `/atsmounttest`（FakePlayer 直接调用服务端入口）5 步全部 PASS：选中 A → A 骑上 B → 解除 → 骑手死亡后清空且不误选当前生物 → 再点已选中的生物取消选中。真实客户端的右键手感、狼/马等原版宠物、重登后选择保留属于手动验证项。

## 物品：三件指南（动物友谊 / 环境保护 / 和平共处）

- 物品 id：`animal_friendship_guide`（小动物友谊指南 / Animal Friendship Guide）、`environmental_guide`（环境保护指南 / Environmental Guide）、`peace_guide`（和平共处指南 / Guide to Peaceful Coexistence），都在创造标签「万物有灵」里，堆叠上限 1，品质 UNCOMMON。
- 判定「背包里带着」＝主背包任意格 + 副手；三件可以同时带，效果按布尔或，不会叠加数值。
- **小动物友谊指南**（携带者本人口径）：携带者打不伤动物（近战、箭、投掷物都按发射者算），动物也不会主动锁定/攻击携带者；疣猪兽这类 Brain 生物每 10 tick 被清理一次 `ATTACK_TARGET`。动物口径 = `Animal`（含疣猪兽）/ `WaterAnimal` / `AmbientCreature`（蝙蝠）；僵尸疣猪兽 `Zoglin`、猪灵、蜘蛛等 Monster 不算。
- **环境保护指南**（主人口径）：这只驯服生物的主人背包里带着它时，这只生物不再破坏方块——苦力怕爆炸、凋零头颅、烈焰人/恶魂点火、末影人搬方块、劫掠兽撞作物、羊吃草、凋零拆方块都走 Forge `EntityMobGriefingEvent`，被 DENY；`ExplosionEvent.Detonate` 再用 `clearToBlow()` 兜底。**实体伤害、粒子和音效照常**，主人离线则无保护。
- **和平共处指南**：同时具备上面两条，无序合成 = 小动物友谊指南 + 环境保护指南。
- 合成（有序，工作台）：友谊 = 书 + 2 小麦 + 2 苹果（`" W " / "ABA" / " W "`）；环保 = 书 + 3 树叶 + 1 玻璃（`" L " / "LBL" / " G "`）。
- 被拦下时会有一句动作栏提示（`showBlockedHint`，1 秒节流）。
- 不新增 Mixin / 网络包 / NBT；不改原版 `mobGriefing` 游戏规则。

### `[guide]` 配置

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 三件指南总开关 |
| `blockDamageToAnimals` | `true` | 友谊指南：携带者打不伤动物 |
| `preventAnimalHostility` | `true` | 友谊指南：动物不主动攻击携带者 |
| `blockTamedMobGriefing` | `true` | 环保指南：主人携带时宠物不破坏方块 |
| `showBlockedHint` | `true` | 拦下攻击时显示动作栏提示 |
| `scanIntervalTicks` | `10` | 清理 Brain 索敌的扫描间隔（tick） |
| `scanRange` | `24` | 扫描半径（格） |

## 验证记录（2026-11-22 收尾）

- `gradlew build --offline` 通过（Java 17 / Forge 47.4.29），最终 jar 不含临时验收命令。
- 开发服 RCON 验收：`/atsexttest setup` → `SUMMARY PASS=29 FAIL=0` / `RESULT: ALL PASS`。覆盖：两张有序配方（材料数 5/9、产物、品质 RARE/EPIC）、坚守者目标结构（protect/assist/retaliate、无 hostile）、未受挑衅无目标、拒绝无关生物、允许还手目标、Brain 目标写入、挨打还手、shift+右键骑乘/下马与普通乘骑流程、粉色信标选择写入并标记区块未保存、宠物吃到范围效果。
- 重启服务器（模拟重进）后 `/atsexttest check` → `SUMMARY PASS=4 FAIL=0`：信标实体仍在、读回 3 个选择且与写入一致、宠物重新获得范围效果。
- 临时命令 `TempExtTestCommand`、测试世界 `run/ats_ext_test`、RCON 脚本 `run/ats_rcon.py`、`undefined/` 探测脚本均已删除；`run/server.properties` 已还原为原配置（world_debug4 / RCON 关 / 端口 25565）。
- 未在无头环境验证：客户端信标界面初始显示、骑乘视角与手感、坚守者实战 AI（服务端断言已覆盖目标读写路径）。

## 兼容：驯养革新（Domestication Innovation）项圈标签

- 安装 **Domestication Innovation 1.7.1（1.20.1，需 Citadel 2.4+）** 后自动生效，不需要在配置里写依赖；未安装时整段兼容跳过。
- 用驯契印 / 镇王印驯服的生物会被 DI 当成「宠物」：主人手持 `domesticationinnovation:collar_tag`（项圈标签，可附上 DI 的宠物附魔）右键即可贴上；标签上的宠物附魔（生命提升、毒抗、两栖、速度等）按 DI 原逻辑存储并 tick。**非主人右键无效、不消耗；未驯契生物不受影响。**
- DI 的 **Deed of Ownership** 可以把已驯契生物转给别的玩家，本模组的封印主人会同步更新（客户端主人显示、后续跟随/战斗判定一并更新）。
- 重复贴标签会按 DI 原逻辑掉落旧标签并替换附魔；DI 的其它宠物机制（主人伤害豁免、宠物床、回忆等）也会把封印生物当宠物，这是 DI 同一套「宠物」判定开关的预期结果。
- 关闭方式：`config/all_things_have_spirits-common.toml` → `domesticationInnovationCompat = false`（默认 `true`）。
- 实现：[DomesticationCompat](src/main/java/org/example/java/all_things_have_spirits/compat/DomesticationCompat.java) 提供封印主人判定；[@Pseudo Mixin](src/main/java/org/example/java/all_things_have_spirits/mixin/compat/DomesticationInnovationTameableMixin.java) 注入 DI 的 `TameableUtils`（`isTamed` / `couldBeTamed` / `isPetOf` / `getOwnerOf` / `getOwnerUUIDOf` / `setOwnerUUIDOf`），只升不降，原版宠物的 DI 路径不变。不新增物品/网络协议/NBT 结构，DI 数据仍由 DI 自己写。
- 已验证：DI 1.7.1 + Citadel 2.6.3 真实 20 组 GameTest（含贴标签、他人拒绝、未封印拒绝、毒抗 tick、Deed 转移、原版宠物判定不变）；测试命令与边界见 [tests/README.md](tests/README.md)。
- 未安装 DI 时启动日志会出现一行 `Error loading class: com/github/alexthe668/domesticationinnovation/...TameableUtils`（Mixin `@Pseudo` 找不到可选目标类的正常 WARN，随后跳过），不影响运行。

## 兼容：Alex's Mobs 虚空蠕虫的肢节同步

- 虚空蠕虫（`alexsmobs:void_worm`）不是一只生物，而是「头 + 一串独立肢节（`alexsmobs:void_worm_part`）」；原模组在肢节被打死时会**分裂**出第二条虫。以前驯服只给头打主人标签，肢节是全新的普通实体，所以断开的那条是野生的。
- 现在用驯契印 / 镇王印驯服虚空蠕虫时，会把**整条肢节链一起打上主人标签**；此后肢节被打死、原模组分裂出的新虫**自动继承同一个主人**，仍然跟着你。之后重新长出来的肢节也会自己继承主人（读档、区块重载同样会补）。
- 已驯服的肢节算友军：你的其它驯契生物不会再把它砍断（玩家自己仍可攻击自己的宠物）。野生虚空蠕虫分裂后**仍然野生**，不会被附近已驯服的虫误认。
- 关闭方式：无需开关，未安装 Alex's Mobs 时整段兼容自动跳过（只用注册名 + 反射，没有编译期依赖）。
- 实现：[VoidWormSegments](src/main/java/org/example/java/all_things_have_spirits/ai/seal/VoidWormSegments.java) 负责链遍历与分裂识别（子肢节标签 → 原模组 `getSplitFromUUID` → 附近最近的已封印蠕虫），封印写入统一走 [SealedMobData](src/main/java/org/example/java/all_things_have_spirits/ai/seal/SealedMobData.java) 的 LivingEntity 通道（肢节不是 Mob，因此不注入 Goal、不设防刷怪）。原先 `SummonOwnerLinker` 里那条「同类 + 受伤才认父」的虚空蠕虫规则已移除（分裂时头虫并未受伤，规则基本不触发，还可能误收野生虫）。
- 已验证：Alex's Mobs 1.22.9 + Citadel 2.6.3 真实 34 组 GameTest（其中 6 组是虚空蠕虫用例：驯服后整链打标签、砍死中间肢节后分裂虫归主人、野生虫分裂仍野生、驯服后重长肢节继承、肢节友军判定、被拉黑的虫不认领）；命令与边界见 [tests/README.md](tests/README.md)。

## 配置文件（`config/all_things_have_spirits-common.toml`）

游戏逻辑全部读运行时快照字段，改完文件执行 `/reload`（或重启）即生效。**所有默认值都等于「加配置之前的行为」**，不动文件就不改变任何玩法。

### `[taming]` 驯服名单与消耗

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `listMode` | `"blacklist"` | `blacklist` = 除名单外都能驯服；`whitelist` = 只有名单内的能驯服 |
| `list` | `[]` | 实体 id 列表，支持 `modid:*` 通配，例如 `["minecraft:warden", "born_in_chaos_v1:*"]` |
| `listIgnoresCreative` | `false` | 创造模式是否无视名单 |
| `consumeOnSuccess` | `true` | 驯服成功是否消耗一个印 |
| `consumeOnFailure` | `true` | 驯服失败是否消耗一个印 |

- **空黑名单 = 全放行**；**空白名单 = 什么都驯不了**（加载时会打一条 WARN 提醒）。
- 名单只管「新驯服」，**自己的宠物重新同步（不消耗、100%）永远放行**——否则把一个生物拉黑后，自己的宠物会变成无法修复的状态。
- 名单同时作用于召唤物主人继承（南瓜伯爵的马、连体骷髅的另一半、虚空蠕虫分裂体……）：名单外的生物不会被自动认领。

### `[taming.contract]` 驯契印 / `[taming.royal]` 镇王印

| 键 | 驯契印默认 | 镇王印默认 | 说明 |
| --- | --- | --- | --- |
| `chance` | `0.5` | `1.0` | 普通生物成功率（0~1） |
| `bossChance` | `0.0` | `0.75` | boss 成功率 |
| `allowBoss` | `false` | `true` | 是否允许对 boss 使用 |
| `requireHealthBelowPlayer` | `true` | `true` | 要求目标生命值低于你 |
| `maxHealthFraction` | `0.0` | `0.3` | 额外接受「低于最大生命值该比例」，0 = 关闭 |
| `bossMaxHealthFraction` | `0.0` | `0.0` | 同上，boss 专用 |
| `maxHealthAbsolute` | `-1.0` | `-1.0` | 额外接受「低于固定生命值」，负数 = 关闭 |

生命条件是**「或」**关系：任一条启用且通过就算合格；**三条全关 = 不做生命值限制**。创造模式始终跳过生命值与概率检查，也永不消耗印。

### `[seal]` 驯契生物 AI

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `protectRange` | `32` | 护主/协战响应距离（格） |
| `hostileRange` | `16` | 主动索敌距离（格） |
| `followStartDistance` / `followStopDistance` | `10` / `4` | 开始/停止跟随的距离（格） |
| `teleportDistance` | `32` | 超过该距离直接传送到主人身边 |
| `followSpeed` / `followSprintSpeed` | `1.0` / `1.3` | 跟随寻路速度倍率（近/远） |
| `followSprintDistance` | `16` | 超过该距离用冲刺速度 |
| `wardenRetaliateAnger` | `80` | 主人挨打时坚守者获得的怒气 |
| `witchSupportCooldownTicks` / `witchSupportRange` | `60` / `16` | 驯服女巫的投掷冷却与支援半径 |

### `[summon]` 召唤物主人继承

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `memoryRadius` | `16` | 「父体死亡 → 子体继承」记忆的生效半径（格） |
| `memorySeconds` | `3.0` | 记忆保留秒数，0 = 关闭记忆 |
| `goetyServantRadius` | `8` | 诡厄巫法仆从的通用继承半径 |
| `adoptNearbyRadius` | `24` | 驯服成功时就近认领已生成子体的半径 |

### `[voidWorm]` 虚空蠕虫

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `segmentSync` | `true` | 驯服时是否同步整条肢节链（关掉就回到「分裂出的那条是野生的」旧行为） |
| `splitInheritRadius` | `16` | 兜底搜索「原主人」的半径 |
| `segmentScanRadius` | `12` | 兜底扫描断链肢节的半径 |

### `[items]` / `[facilities]` 物品与方块设施

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `items.allSoulsRingCapacity` | `10` | 万灵归藏戒容量（1~54，**需客户端与服务端一致**） |
| `items.allSoulsReachBoundPets` | `10` | 万灵归咫尺可绑定的宠物数 |
| `items.combUseTicks` / `combCooldownMinSeconds` / `combCooldownMaxSeconds` | `40` / `300` / `600` | 梳子的长按时长与冷却区间 |
| `items.frisbeeFlyTicks` / `frisbeeMaxBounces` / `frisbeeLifeSeconds` | `60` / `6` / `20` | 飞盘的飞行时长、弹跳次数、存在时间 |
| `facilities.petBedSearchRadius` / `petBedEnemyRadius` | `16` / `8` | 宠物床搜索半径、遇敌离床半径 |
| `facilities.chickenFeederFeedIntervalTicks` / `chickenFeederFeedRadius` / `chickenFeederBabyBoostTicks` | `20` / `1.0` / `200` | 小鸡喂食器节奏、范围、幼年加速 |
| `facilities.feedingBowlAttractRadius` / `feedingBowlContactRadius` | `8` / `1.5` | 饲料盆吸引半径与进食判定距离 |

### 根级键（保持旧路径不变）

`domesticationInnovationCompat`（默认 `true`）、`pinkBeaconPetRecall`（默认 `true`）、`pinkBeaconPetRecallRadius`（默认 `32`）。

### 刻意不做成配置的

- 物品的堆叠数与品质（`Item.Properties` 在注册期读取，改配置也不会生效）。
- 粉色信标可选效果上限、数据包常量（协议与客户端 GUI 强耦合，改一边就会不同步）。
- 小鸡喂食器容量、饲料盆层数（影响已存档方块数据）。
- 客户端渲染用的像素坐标常量。
- 宠物击杀的成就归属（`player_killed_entity` 判据）：它只修原版成就判定，不改统计/掉落，作为行为修复不做开关。

工具提示已跟着配置走：改了成功率 / 生命条件，印的说明文字会自动变成当前数值，不再硬编码「50%」。

## 验证记录（2026-11-26 宠物击杀成就）

- `gradlew.bat runGameTestServer -PatsCompatTests --offline`：32 条 base GameTest 全过（新增 4 条宠物击杀成就归属）。
- `gradlew.bat runGameTestServer -PatsGoetyTests --offline`：56 条全过（base 32 + Goety 套件 24，含新增 2 条）。
- `gradlew.bat build --offline` 重混淆构建通过；`python tests/verify-release.py --game-tests 32` 通过，确认新类在发布包内且不含测试类。
- 未验证：真实客户端成就弹窗、多人网络同步、第三方私有数据宠物的主人推断。

## 验证记录（2026-11-27 猪灵/蛮兵索敌）

- 根因：1.20.1 的 `Piglin` / `PiglinBrute` 是 Brain 驱动，`MeleeAttack` 只读 `ATTACK_TARGET` 记忆，旧实现只调用 `mob.setTarget` 因此它们站着不打；且它们 FIGHT activity 的 `StopAttackingIfTargetInvalid` 谓词要求目标出现在 `findNearestValidAttackTarget` 里，该查找优先读 `ANGRY_AT`，所以必须同时写怒气记忆。
- 修复：新增 [SealedBrainTargeting](src/main/java/org/example/java/all_things_have_spirits/ai/seal/SealedBrainTargeting.java)，在三个目标 Goal 的 `tick()` 里于 Brain tick 之前同步 `ATTACK_TARGET` / `ANGRY_AT` / `Activity.FIGHT`，`stop()` 清理；坚守者路径不变、不新增 Mixin。
- `gradlew.bat runGameTestServer -PatsCompatTests --offline`：36 条 base 全过（新增 4 条猪灵/蛮兵索敌回归）。
- `gradlew.bat runGameTestServer -PatsGoetyTests --offline`：60 条全过（base 36 + Goety 24）。
- `gradlew.bat build --offline` 后 `python tests/verify-release.py --game-tests 36` 通过，发布包包含 `SealedBrainTargeting` 且不含测试类。
- 未验证：真实客户端手感、持弩猪灵远程攻击、疣猪兽/僵尸疣猪兽、猪灵附近有僵尸猪灵时的原版回避行为。

## 驯服状态继承（感染 / 治愈 / 僵尸化）

- **口径**：一只驯服生物经原版转换后，新生物继续归同一个主人，并完整拿到驯契待遇（主人 UUID 标签、护主 / 协战 / 跟随 AI、不因距离消失、已驯服 boss 不显示血条、参与「驯契生物不互相攻击」）。主人离线时标签照写，上线后生效。
- **覆盖范围**（同一个注入点，`Mob#convertTo`）：村民被僵尸 / 僵尸村民咬死变僵尸村民、僵尸淹死变溺尸、僵尸村民被治愈变村民、猪灵变僵尸猪灵、疣猪兽变僵尸疣猪兽、村民雷劈变女巫、猪雷劈变僵尸猪灵。
- **归属解析顺序**：被转换生物自己的主人标签 → 感染 / 杀死它的那只生物的主人 → `getKillCredit()` 兜底。所以「你的驯服僵尸咬死的村民」会变成你的驯服僵尸村民。
- **不继承的情况**：来源生物本来没有主人（野僵尸咬死的村民仍是野僵尸村民），或 `inheritOwnerOnConversion` 关掉时。
- **冲突策略**：转换结果若已经属于别的玩家，`conversionConflict` = `override`（默认，改成继承来的主人）/ `keep`（保留原主人）。
- **感染概率不改变**：仍是普通难度 50%、困难 100%，本轮只做归属继承。
- 实现：`Zombie#killedEntity` 里的村民感染走的是 `Mob#convertTo`，它**不触发** Forge 的 `LivingConversionEvent`（只有 Pig / 溺尸 / 治愈 / 猪灵僵尸化 / 疣猪兽僵尸化 / 女巫那些手工调用点才发），因此由 [MobConvertToMixin](src/main/java/org/example/java/all_things_have_spirits/mixin/MobConvertToMixin.java) 在 `convertTo` 的 RETURN 处回调 [ConversionInheritance](src/main/java/org/example/java/all_things_have_spirits/ai/seal/ConversionInheritance.java)，不修改任何原版方法体。

| 配置键 | 默认 | 说明 |
| --- | --- | --- |
| `seal.inheritOwnerOnConversion` | `true` | 转换后是否继承主人与驯契待遇 |
| `seal.conversionConflict` | `override` | 结果已有别的玩家主人时：`override` 覆盖 / `keep` 保留 |

## 验证记录（2026-11-27 驯服状态继承）

- 新增 `MobConvertToMixin` + `ConversionInheritance`，覆盖全部 `Mob#convertTo` 转换链；新增 `[seal] inheritOwnerOnConversion` / `conversionConflict` 两个键。
- base GameTest：`gradlew.bat runGameTestServer -PatsCompatTests --offline` → **56** 条全过（新增 5 条：感染继承、野生对照、溺尸继承、治愈继承、配置关闭）。
- Goety：`gradlew.bat runGameTestServer -PatsGoetyTests --offline` → **80** 条全过。
- `gradlew.bat build --offline` 后 `python tests/verify-release.py --game-tests 56` 通过。
- 未验证：真实客户端观感；村民交易数据在转换后仍由原版逻辑处理，本功能不额外保留。

## 验证记录（2026-11-27 三件指南）

- 新增三件指南物品（小动物友谊 / 环境保护 / 和平共处），进现有「万物有灵」标签页；和平共处 = 前两件无序合成。
- 修复思路：动物和平走 `LivingAttackEvent`/`LivingHurtEvent` 双向取消 + `LivingChangeTargetEvent` + Brain `ATTACK_TARGET` 节流清理；环境保护走 `EntityMobGriefingEvent` + `ExplosionEvent.Detonate#clearToBlow()`，不取消爆炸本体。
- base GameTest：`gradlew.bat runGameTestServer -PatsCompatTests --offline` → **51** 条全过（新增 15 条：友谊 6 / 环保 6 / 和平 3）。
- Goety：`gradlew.bat runGameTestServer -PatsGoetyTests --offline` → **75** 条全过（base 51 + Goety 24）。
- `gradlew.bat build --offline` 后 `python tests/verify-release.py --game-tests 51` 通过；发布包含 GuideItem/GuideKind/GuideEffects、两个事件类、三套 model/texture/recipe 与中英 lang。
- 未验证：真实客户端手感；`Zoglin` 等未驯服/非动物实体不在友谊指南范围；玩家携带友谊指南时同样打不伤自己与他人的宠物（这是「不伤害动物」的直接推论）。





