# 原版马模型（1.20.1）— 从「模组测试.jar」里找到的东西

## 一句话结论

那个 jar 里**没有模型文件**，只有贴图；原版马的模型是 Java 代码 net.minecraft.client.model.HorseModel，
在 jar 里对应混淆类 fbq.class（ChestedHorseModel = fat.class）。本目录放的就是它的可读源码与部件几何。

## 扫描证据（对 F:\我的世界\versions\1\.minecraft\versions\模组测试\模组测试.jar）

| 项 | 结果 |
|---|---|
| 文件性质 | 原版 1.20.1 客户端 jar（22.0 MB / 20953 条目 / 7436 个混淆 class / Main-Class=net.minecraft.client.Main） |
| 马贴图 | assets/minecraft/textures/entity/horse/ 下共 19 张（15 张马/驴/骡/亡灵马 + armor/ 4 张马铠），与官方 client-extra.jar **19/19 sha1 相同** |
| 马铠贴图 | horse/armor/ 下 4 张（leather/iron/gold/diamond），已一并解包 |
| 模型资源 | models/entity = 0；.geo.json / .bbmodel / .obj / .animation.json = 0 |
| 模型代码 | fbq.class = HorseModel，fat.class = ChestedHorseModel（由 build/extractSrg/output.srg 映射） |
| 引用关系 | Lfbq; 被 fsv/fpo/frq/fnu/foh/fsu 等渲染器类引用 |

## 本目录文件

| 文件 | 说明 |
|---|---|
| HorseModel.java | 马的几何模型（body/head/腿/尾巴/鞍/耳朵…共 23 个部件） |
| ChestedHorseModel.java | 驴/骡/羊驼：在 HorseModel 基础上加 2 个箱子 + 2 只耳朵（4 个附加部件） |
| HorseRenderer.java | 马渲染器：贴图选择、幼马缩放、马铠/花纹 layer 的挂载 |
| ../horse/textures/ | 15 张实体贴图 + armor/ 4 张马铠贴图 |

源码取自本机 NeoForge 1.20.1 的 sources 产物（sourcesAndCompiledWithNeoForge_*.jar，官方映射）。
p_170670_ 是反编译工具给 CubeDeformation 参数起的名字，cubedeformation 是幼马腿用的局部变量。

## 部件几何表（HorseModel.createBodyMesh(CubeDeformation)，共 23 个）

坐标单位 = 模型像素（1 像素 = 1/16 方块）。立方体 offset/尺寸 是 box 相对父部件的偏移与大小；pivot = PartPose 的挂点。

| # | 部件 | 父部件 | 贴图 UV | 立方体 offset (x,y,z) | 尺寸 (w,h,d) | 形变 | pivot / 旋转 |
|---|---|---|---|---|---|---|---|
| 1 | body | (root) | 0,32 | (-5.0, -8.0, -17.0) | (10.0, 10.0, 22.0) | new CubeDeformation(0.05F) | offset(0.0F, 11.0F, 5.0F) |
| 2 | head_parts | (root) | 0,35 | (-2.05, -6.0, -2.0) | (4.0, 12.0, 7.0) | - | offsetAndRotation(0.0F, 4.0F, -12.0F, PI/6, 0.0F, 0.0F) |
| 3 | head | head_parts | 0,13 | (-3.0, -11.0, -2.0) | (6.0, 5.0, 7.0) | p_170670_ | ZERO |
| 4 | mane | head_parts | 56,36 | (-1.0, -11.0, 5.01) | (2.0, 16.0, 2.0) | p_170670_ | ZERO |
| 5 | upper_mouth | head_parts | 0,25 | (-2.0, -11.0, -7.0) | (4.0, 5.0, 5.0) | p_170670_ | ZERO |
| 6 | left_hind_leg（mirror） | (root) | 48,21 | (-3.0, -1.01, -1.0) | (4.0, 11.0, 4.0) | p_170670_ | offset(4.0F, 14.0F, 7.0F) |
| 7 | right_hind_leg | (root) | 48,21 | (-1.0, -1.01, -1.0) | (4.0, 11.0, 4.0) | p_170670_ | offset(-4.0F, 14.0F, 7.0F) |
| 8 | left_front_leg（mirror） | (root) | 48,21 | (-3.0, -1.01, -1.9) | (4.0, 11.0, 4.0) | p_170670_ | offset(4.0F, 14.0F, -12.0F) |
| 9 | right_front_leg | (root) | 48,21 | (-1.0, -1.01, -1.9) | (4.0, 11.0, 4.0) | p_170670_ | offset(-4.0F, 14.0F, -12.0F) |
| 10 | left_hind_baby_leg（mirror） | (root) | 48,21 | (-3.0, -1.01, -1.0) | (4.0, 11.0, 4.0) | cubedeformation | offset(4.0F, 14.0F, 7.0F) |
| 11 | right_hind_baby_leg | (root) | 48,21 | (-1.0, -1.01, -1.0) | (4.0, 11.0, 4.0) | cubedeformation | offset(-4.0F, 14.0F, 7.0F) |
| 12 | left_front_baby_leg（mirror） | (root) | 48,21 | (-3.0, -1.01, -1.9) | (4.0, 11.0, 4.0) | cubedeformation | offset(4.0F, 14.0F, -12.0F) |
| 13 | right_front_baby_leg | (root) | 48,21 | (-1.0, -1.01, -1.9) | (4.0, 11.0, 4.0) | cubedeformation | offset(-4.0F, 14.0F, -12.0F) |
| 14 | tail | body | 42,36 | (-1.5, 0.0, 0.0) | (3.0, 14.0, 4.0) | p_170670_ | offsetAndRotation(0.0F, -5.0F, 2.0F, PI/6, 0.0F, 0.0F) |
| 15 | saddle | body | 26,0 | (-5.0, -8.0, -9.0) | (10.0, 9.0, 9.0) | new CubeDeformation(0.5F) | ZERO |
| 16 | left_saddle_mouth | head_parts | 29,5 | (2.0, -9.0, -6.0) | (1.0, 2.0, 2.0) | p_170670_ | ZERO |
| 17 | right_saddle_mouth | head_parts | 29,5 | (-3.0, -9.0, -6.0) | (1.0, 2.0, 2.0) | p_170670_ | ZERO |
| 18 | left_saddle_line | head_parts | 32,2 | (3.1, -6.0, -8.0) | (0.0, 3.0, 16.0) | - | rotation(-PI/6, 0.0F, 0.0F) |
| 19 | right_saddle_line | head_parts | 32,2 | (-3.1, -6.0, -8.0) | (0.0, 3.0, 16.0) | - | rotation(-PI/6, 0.0F, 0.0F) |
| 20 | head_saddle | head_parts | 1,1 | (-3.0, -11.0, -1.9) | (6.0, 5.0, 6.0) | new CubeDeformation(0.22F) | ZERO |
| 21 | mouth_saddle_wrap | head_parts | 19,0 | (-2.0, -11.0, -4.0) | (4.0, 5.0, 2.0) | new CubeDeformation(0.2F) | ZERO |
| 22 | left_ear | head | 19,16 | (0.55, -13.0, 4.0) | (2.0, 3.0, 1.0) | new CubeDeformation(-0.001F) | ZERO |
| 23 | right_ear | head | 19,16 | (-2.55, -13.0, 4.0) | (2.0, 3.0, 1.0) | new CubeDeformation(-0.001F) | ZERO |

### 腿（挂马掌会用到的部分）

成马 4 条腿：left_hind_leg / right_hind_leg / left_front_leg / right_front_leg，每条 box 是 4x11x4、贴图 UV 48,21，
pivot 在 (+/-4, 14, 7 或 -12)：后腿 z=7、前腿 z=-12。右侧是普通 box，左侧用 .mirror()。
另有一套幼马腿 *_baby_leg（pivot 与成马相同，形变不同），渲染器按 isBaby 切换可见性。
要让马掌跟着腿动，应把马掌部件挂在对应 leg 的 PartDefinition 下，或在 ModelPart 上再挂一层。

## 怎么改马模型（1.20.1 没有 JSON 实体模型）

1. 复制一份 HorseModel（extends AgeableListModel<Horse>，在 createBodyMesh(CubeDeformation) 里加/改 PartDefinition；headParts()/bodyParts() 决定成马/幼马哪些部件可见）；
2. 写 EntityRenderer / 继承 HorseRenderer，在 EntityRenderersEvent.RegisterRenderers 里替换 EntityType.HORSE 的渲染器（原版构造是 new HorseModel<>(ctx.bakeLayer(ModelLayers.HORSE))，并挂 HorseMarkingLayer + HorseArmorLayer）；
3. 或者用 Mixin 改 LayerDefinitions.createRoots()（把 ModelLayers.HORSE 的定义换成你的 MeshDefinition）/ HorseRenderer.getTextureLocation。

贴图路径：assets/minecraft/textures/entity/horse/horse_{color}.png（毛色变体）与 horse_markings_*.png（花纹层），马铠在 horse/armor/horse_armor_*.png。

## 校验记录

- 贴图：19 张（15 张实体 + 4 张马铠），sha1 与官方 client-extra.jar 全部一致（0 差异）。
- 部件：HorseModel.java 中 addOrReplaceChild 调用 23 处，与本表 23 行一致；ChestedHorseModel.java 4 处。
- 混淆类：fbq.class、fat.class 都在目标 jar 内存在，映射来自 build/extractSrg/output.srg。
## Blockbench 打开方式

- 直接 File → Open Model 选 HorseModel.bbmodel（Blockbench 原生格式，可编辑；horse_brown.png 已内嵌，64×64）。
- 备选 HorseModel.geo.json（Bedrock 实体模型格式，Blockbench 也能直接导入，box UV 与 Java 相同）。
- 坐标：Java 模型 Y 轴向下，导出时已翻成 Blockbench 的 Y 轴向上；Z 轴保持原方向。
- 幼马腿在 Java 里是 Y 方向单向形变 extend(0, 5.5, 0)，.bbmodel 的 inflate 只能三轴同值，所以幼马腿按 inflate=0 导出（成马腿不受影响）。
- 换毛色：把内嵌贴图替换成其他 horse_*.png（cream/chestnut/black/gray/darkbrown/white）即可。
