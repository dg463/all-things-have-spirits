package org.example.java.all_things_have_spirits;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.example.java.all_things_have_spirits.brewing.PotionUpgradeRecipe;
import org.example.java.all_things_have_spirits.ai.seal.SealPolicy;
import org.example.java.all_things_have_spirits.item.CombItem;
import org.example.java.all_things_have_spirits.item.FeedItem;
import org.example.java.all_things_have_spirits.item.WildHuntGuideItem;
import org.example.java.all_things_have_spirits.network.CombNetwork;
import org.example.java.all_things_have_spirits.network.SealOwnerNetwork;
import org.example.java.all_things_have_spirits.effect.RobustEffect;
import org.example.java.all_things_have_spirits.effect.VitalityEffect;
import org.example.java.all_things_have_spirits.frisbee.FrisbeeEntity;
import org.example.java.all_things_have_spirits.frisbee.FrisbeeItem;
import org.example.java.all_things_have_spirits.horseshoe.HorseshoeItem;
import org.example.java.all_things_have_spirits.block.ChickenFeederBlock;
import org.example.java.all_things_have_spirits.block.ChickenFeederBlockEntity;
import org.example.java.all_things_have_spirits.block.FeedingBowlBlock;
import org.example.java.all_things_have_spirits.block.FeedingBowlBlockEntity;
import org.example.java.all_things_have_spirits.block.PetBedBlock;
import org.example.java.all_things_have_spirits.block.PetBedBlockEntity;
import org.example.java.all_things_have_spirits.block.PetBedItem;
import org.example.java.all_things_have_spirits.block.PinkBeaconBlock;
import org.example.java.all_things_have_spirits.block.PinkBeaconBlockEntity;
import org.example.java.all_things_have_spirits.brewing.RobustBrewingRecipe;
import org.example.java.all_things_have_spirits.compat.DomesticationCompat;
import org.example.java.all_things_have_spirits.item.AllSoulsRingItem;
import org.example.java.all_things_have_spirits.item.AllSoulsWithinReachItem;
import org.example.java.all_things_have_spirits.item.GoldenTreatItem;
import org.example.java.all_things_have_spirits.item.GuideItem;
import org.example.java.all_things_have_spirits.ai.guide.GuideKind;
import org.example.java.all_things_have_spirits.item.MountSelectorItem;
import org.example.java.all_things_have_spirits.item.TamingContractSealItem;
import org.example.java.all_things_have_spirits.attribute.ModAttributes;
import org.example.java.all_things_have_spirits.loot.ModLootModifiers;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/mods.toml file
@Mod(All_things_have_spirits.MODID)
public class All_things_have_spirits {

    // Define mod id in a common place for everything to reference
    public static final String MODID = "all_things_have_spirits";
    // Directly reference a slf4j logger
    private static final Logger LOGGER = LogUtils.getLogger();
    // Create a Deferred Register to hold Items which will all be registered under the "all_things_have_spirits" namespace
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    // Create a Deferred Register to hold Blocks which will all be registered under the "all_things_have_spirits" namespace
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    // Create a Deferred Register to hold BlockEntityTypes
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
    // Create a Deferred Register to hold CreativeModeTabs which will all be registered under the "all_things_have_spirits" namespace
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // 狼牙系列材料：普通狼牙与远古狼牙
    public static final RegistryObject<Item> WOLF_FANG = ITEMS.register("wolf_fang", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ANCIENT_WOLF_FANG = ITEMS.register("ancient_wolf_fang", () -> new Item(new Item.Properties()));
    // 四种马掌：可装备在马铠下方的马掌槽（护甲加成 / 速度乘算加成）
    public static final RegistryObject<Item> IRON_HORSESHOE = ITEMS.register("iron_horseshoe", () -> new HorseshoeItem(2.0D, 0.12D, "horseshoe_iron"));
    public static final RegistryObject<Item> GOLDEN_HORSESHOE = ITEMS.register("golden_horseshoe", () -> new HorseshoeItem(1.0D, 0.18D, "horseshoe_golden"));
    public static final RegistryObject<Item> DIAMOND_HORSESHOE = ITEMS.register("diamond_horseshoe", () -> new HorseshoeItem(3.0D, 0.18D, "horseshoe_diamond"));
    public static final RegistryObject<Item> NETHERITE_HORSESHOE = ITEMS.register("netherite_horseshoe", () -> new HorseshoeItem(4.0D, 0.22D, "horseshoe_netherite"));
    // 金骨头 / 金鳕鱼：喂给狼 / 猫，100% 直接驯服并获得金苹果的药水效果
    public static final RegistryObject<Item> GOLDEN_BONE = ITEMS.register("golden_bone",
            () -> new GoldenTreatItem(entity -> entity instanceof Wolf, "entity.minecraft.wolf"));
    public static final RegistryObject<Item> GOLDEN_COD = ITEMS.register("golden_cod",
            () -> new GoldenTreatItem(entity -> entity instanceof Cat, "entity.minecraft.cat"));
    // 飞盘：右键掷出，撞方块弹跳，一段时间后飞回手里
    public static final RegistryObject<Item> FRISBEE = ITEMS.register("frisbee", FrisbeeItem::new);
    // 万灵归咫尺：右键绑定宠物，手持发光，长按右键召唤，耐久 16
    public static final RegistryObject<Item> ALL_SOULS_WITHIN_REACH = ITEMS.register("all_souls_within_reach",
            AllSoulsWithinReachItem::new);
    // 万灵归藏戒：左键收容自己的驯服宠物（最多 10 只），右键放出 / 长按全部放出，按住 X 轮盘切换
    public static final RegistryObject<Item> ALL_SOULS_RING = ITEMS.register("all_souls_ring",
            AllSoulsRingItem::new);
    // 好感度放大镜：手持时在准心旁显示目标生物当前的好感等级图标（1-5 级）
    public static final RegistryObject<Item> FAVOR_MAGNIFIER = ITEMS.register("favor_magnifier",
            () -> new Item(new Item.Properties().stacksTo(1)));
    // 梳子：对自己的宠物长按右键梳毛 2 秒，给好感度并进入冷却
    public static final RegistryObject<Item> COMB = ITEMS.register("comb",
            () -> new CombItem(new Item.Properties().stacksTo(1)));
    // 饲料：右键任意可繁殖的成年动物，使其进入求偶状态（无序合成：2 胡萝卜 + 2 马铃薯 + 2 小麦）
    public static final RegistryObject<Item> FEED = ITEMS.register("feed", FeedItem::new);
    // 驯契印：右键生物，按动态概率驯服并写入主人标签
    //   （目标当前血量越低、目标最大生命越接近玩家生命上限，概率越高；最高 80%，对 boss 无效）
    public static final RegistryObject<Item> TAMING_CONTRACT_SEAL = ITEMS.register("taming_contract_seal",
            () -> new TamingContractSealItem(SealPolicy.CONTRACT));
    // 镇王印：同样的动态概率，最高 90%；对普通生物额外 +20 个百分点（封顶 100%）；
    //   可驯服 boss（按 90% 上限），驯服后隐藏 boss 血条
    public static final RegistryObject<Item> KING_SEAL = ITEMS.register("king_seal",
            () -> new TamingContractSealItem(SealPolicy.ROYAL));
    // 乘骑选择器：右键自己的驯服生物选为骑手，再右键第二只让它骑上去；再次右键这对组合可分开
    public static final RegistryObject<Item> MOUNT_SELECTOR = ITEMS.register("mount_selector",
            () -> new MountSelectorItem(new Item.Properties().stacksTo(1)));
    // 三件指南：小动物友谊 / 环境保护 / 和平共处（效果见 GuideKind，和平共处由前两件合成）
    public static final RegistryObject<Item> ANIMAL_FRIENDSHIP_GUIDE = ITEMS.register("animal_friendship_guide",
            () -> new GuideItem(GuideKind.ANIMAL_FRIENDSHIP));
    public static final RegistryObject<Item> ENVIRONMENTAL_GUIDE = ITEMS.register("environmental_guide",
            () -> new GuideItem(GuideKind.ENVIRONMENTAL));
    public static final RegistryObject<Item> PEACE_GUIDE = ITEMS.register("peace_guide",
            () -> new GuideItem(GuideKind.PEACE));
    // 狂野狩猎指南：宠物每击杀一种新的敌人，携带者的宠物 +1% 全伤害 / +1.5% 最大生命；Shift 展开列表
    public static final RegistryObject<Item> WILD_HUNT_GUIDE = ITEMS.register("wild_hunt_guide",
            WildHuntGuideItem::new);
    // 宠物床：Blockbench 导出的床形装饰方块，可朝四个水平方向放置
    public static final RegistryObject<Block> PET_BED_BLOCK = BLOCKS.register("pet_bed", PetBedBlock::new);
    public static final RegistryObject<BlockEntityType<PetBedBlockEntity>> PET_BED_BE = BLOCK_ENTITIES.register("pet_bed",
            () -> BlockEntityType.Builder.of(PetBedBlockEntity::new, PET_BED_BLOCK.get()).build(null));
    public static final RegistryObject<Item> PET_BED_ITEM = ITEMS.register("pet_bed",
            () -> new PetBedItem(PET_BED_BLOCK.get(), new Item.Properties()));
    // 粉色信标：和原版信标同样的金字塔/增益/界面，默认粉色光柱
    public static final RegistryObject<Block> PINK_BEACON_BLOCK = BLOCKS.register("pink_beacon",
            () -> new PinkBeaconBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(Blocks.BEACON)
                    .lightLevel(state -> 15)));
    public static final RegistryObject<BlockEntityType<PinkBeaconBlockEntity>> PINK_BEACON_BE = BLOCK_ENTITIES.register("pink_beacon",
            () -> BlockEntityType.Builder.of(PinkBeaconBlockEntity::new, PINK_BEACON_BLOCK.get()).build(null));
    public static final RegistryObject<Item> PINK_BEACON_ITEM = ITEMS.register("pink_beacon",
            () -> new BlockItem(PINK_BEACON_BLOCK.get(), new Item.Properties().rarity(Rarity.RARE)));
    // 小鸡喂食器：右键放种子，自动喂附近的小鸡
    public static final RegistryObject<Block> CHICKEN_FEEDER_BLOCK = BLOCKS.register("chicken_feeder",
            () -> new ChickenFeederBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties
                    .copy(Blocks.OAK_PLANKS).noOcclusion()));
    public static final RegistryObject<BlockEntityType<ChickenFeederBlockEntity>> CHICKEN_FEEDER_BE = BLOCK_ENTITIES.register("chicken_feeder",
            () -> BlockEntityType.Builder.of(ChickenFeederBlockEntity::new, CHICKEN_FEEDER_BLOCK.get()).build(null));
    public static final RegistryObject<Item> CHICKEN_FEEDER_ITEM = ITEMS.register("chicken_feeder",
            () -> new BlockItem(CHICKEN_FEEDER_BLOCK.get(), new Item.Properties()));
    // 喂食盆：相邻同类方块会自动打通成一片的装饰方块
    public static final RegistryObject<Block> FEEDING_BOWL_BLOCK = BLOCKS.register("feeding_bowl",
            () -> new FeedingBowlBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties
                    .copy(Blocks.OAK_PLANKS).noOcclusion()));
    public static final RegistryObject<Item> FEEDING_BOWL_ITEM = ITEMS.register("feeding_bowl",
            () -> new BlockItem(FEEDING_BOWL_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<FeedingBowlBlockEntity>> FEEDING_BOWL_BE = BLOCK_ENTITIES.register("feeding_bowl",
            () -> BlockEntityType.Builder.of(FeedingBowlBlockEntity::new, FEEDING_BOWL_BLOCK.get()).build(null));
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final RegistryObject<EntityType<FrisbeeEntity>> FRISBEE_ENTITY = ENTITY_TYPES.register("frisbee",
            () -> EntityType.Builder.<FrisbeeEntity>of(FrisbeeEntity::new, MobCategory.MISC).sized(0.4F, 0.4F)
                    .clientTrackingRange(8).updateInterval(1).build("frisbee"));
    // 自定义粒子：宠物在宠物床上休息时冒出的「睡眠」粒子
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, MODID);
    public static final RegistryObject<SimpleParticleType> SLEEP_PARTICLE = PARTICLES.register("sleep",
            () -> new SimpleParticleType(false));
    // 状态效果：健壮（每级 +10% 造成伤害）与活力（每级 +20% 生命上限）
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, MODID);
    public static final RegistryObject<MobEffect> ROBUST_EFFECT = MOB_EFFECTS.register("robust", RobustEffect::new);
    // 药水注册表：健壮药水（健壮 I，3:00），由粗制药水 + 狼牙酿出
    public static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(ForgeRegistries.POTIONS, MODID);
    public static final RegistryObject<Potion> ROBUST_POTION = POTIONS.register("robust",
            () -> new Potion("robust", new MobEffectInstance(ROBUST_EFFECT.get(), 3600)));
    // 原版规则的两条升级线：长效（8:00）与强化（II 级 1:30）
    public static final RegistryObject<Potion> LONG_ROBUST_POTION = POTIONS.register("long_robust",
            () -> new Potion("long_robust", new MobEffectInstance(ROBUST_EFFECT.get(), 9600)));
    public static final RegistryObject<Potion> STRONG_ROBUST_POTION = POTIONS.register("strong_robust",
            () -> new Potion("strong_robust", new MobEffectInstance(ROBUST_EFFECT.get(), 1800, 1)));
    public static final RegistryObject<MobEffect> VITALITY_EFFECT = MOB_EFFECTS.register("vitality", VitalityEffect::new);

    // 创造模式标签页「万物有灵」，放在战斗标签页之后
    public static final RegistryObject<CreativeModeTab> TAB = CREATIVE_MODE_TABS.register("tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.all_things_have_spirits.tab"))
            .withTabsBefore(CreativeModeTabs.COMBAT).icon(() -> PINK_BEACON_ITEM.get().getDefaultInstance()).displayItems((parameters, output) -> {
        output.accept(WOLF_FANG.get());
        output.accept(ANCIENT_WOLF_FANG.get());
        output.accept(IRON_HORSESHOE.get());
        output.accept(GOLDEN_HORSESHOE.get());
        output.accept(DIAMOND_HORSESHOE.get());
        output.accept(NETHERITE_HORSESHOE.get());
        output.accept(GOLDEN_BONE.get());
        output.accept(GOLDEN_COD.get());
        output.accept(FRISBEE.get());
        output.accept(ALL_SOULS_WITHIN_REACH.get());
        output.accept(ALL_SOULS_RING.get());
        output.accept(FAVOR_MAGNIFIER.get());
        output.accept(COMB.get());
        output.accept(FEED.get());
        output.accept(TAMING_CONTRACT_SEAL.get());
        output.accept(KING_SEAL.get());
        output.accept(MOUNT_SELECTOR.get());
        output.accept(PET_BED_ITEM.get());
        output.accept(PINK_BEACON_ITEM.get());
        output.accept(CHICKEN_FEEDER_ITEM.get());
        output.accept(FEEDING_BOWL_ITEM.get());
        output.accept(ANIMAL_FRIENDSHIP_GUIDE.get());
        output.accept(ENVIRONMENTAL_GUIDE.get());
        output.accept(PEACE_GUIDE.get());
        output.accept(WILD_HUNT_GUIDE.get());
    }).build());

    public All_things_have_spirits() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        // Register the Deferred Register to the mod event bus so items get registered
        ITEMS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so blocks get registered
        BLOCKS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so block entities get registered
        BLOCK_ENTITIES.register(modEventBus);
        // Register the Deferred Register to the mod event bus so tabs get registered
        CREATIVE_MODE_TABS.register(modEventBus);
        // Register the Deferred Register for our global loot modifier serializers
        ModLootModifiers.SERIALIZERS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so entity types get registered
        ENTITY_TYPES.register(modEventBus);
        // Register the Deferred Register to the mod event bus so particle types get registered
        PARTICLES.register(modEventBus);
        // Register the Deferred Register to the mod event bus so mob effects get registered
        MOB_EFFECTS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so potions get registered
        POTIONS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so attributes get registered
        ModAttributes.ATTRIBUTES.register(modEventBus);
        // 网络通道：只用于同步梳毛冷却给客户端
        CombNetwork.register();
        // 驯契生物的主人 UUID：S2C 数据包，供客户端好感度放大镜 / 梳子判定
        SealOwnerNetwork.register();

        // Register ourselves for server and other game events we are interested in
        MinecraftForge.EVENT_BUS.register(this);

        // Register our mod's ForgeConfigSpec so that Forge can create and load the config file for us
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        // Some common setup code
        LOGGER.info("HELLO FROM COMMON SETUP");

        // 宠物信标：注册“满级 3 个选择”的提交包；效果表不再全局替换，普通信标保持原版
        org.example.java.all_things_have_spirits.network.ModNetwork.register();

        // 酿造：粗制药水 + 狼牙 → 健壮药水（普通/喷溅/滞留均可，保留原容器）
        //       健壮药水 + 红石粉 → 长效健壮药水；健壮药水 + 荧石粉 → 强化健壮药水
        event.enqueueWork(() -> {
            BrewingRecipeRegistry.addRecipe(new RobustBrewingRecipe());
            BrewingRecipeRegistry.addRecipe(new PotionUpgradeRecipe(
                    ROBUST_POTION.get(), Items.REDSTONE, LONG_ROBUST_POTION.get()));
            BrewingRecipeRegistry.addRecipe(new PotionUpgradeRecipe(
                    ROBUST_POTION.get(), Items.GLOWSTONE_DUST, STRONG_ROBUST_POTION.get()));
        });

        // 驯养革新（Domestication Innovation）兼容自检：未安装时静默，已安装时确认宠物 API 仍在
        DomesticationCompat.initApiCheck();

        // 让三本指南可以放进「古旧书袋」(神秘遗物扩展)：反射追加到书袋可存放列表
        org.example.java.all_things_have_spirits.compat.EnigmaticAddonsCompat.installBagWhitelist(
                ANIMAL_FRIENDSHIP_GUIDE.get(), ENVIRONMENTAL_GUIDE.get(), PEACE_GUIDE.get(), WILD_HUNT_GUIDE.get());
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // Do something when the server starts
        LOGGER.info("HELLO from server starting");
    }

    // You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
    @Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            // Some client setup code
            LOGGER.info("HELLO FROM CLIENT SETUP");
            LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
        }
    }
}
