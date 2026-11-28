package org.example.java.all_things_have_spirits;

import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import org.slf4j.Logger;

/**
 * 本模组的全部可配置数值。
 * <p>
 * 约定：{@code ForgeConfigSpec.*Value} 只负责读写 TOML；游戏逻辑一律读下面那批
 * {@code public static} 快照字段。{@link #onLoad(ModConfigEvent)} 在配置加载与热重载时刷新它们，
 * 所以改完文件执行 {@code /reload}（或重启）即可生效，不需要重进世界。</p>
 * <p>所有默认值都与「加配置之前的行为」逐条等价：不动配置文件不会改变任何玩法。</p>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Config {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    // ---------- 默认值（同时给 resetToDefaults 与文档使用） ----------
    public static final String DEFAULT_TAMING_LIST_MODE = "blacklist";
    public static final boolean DEFAULT_TAMING_LIST_IGNORES_CREATIVE = false;
    public static final boolean DEFAULT_CONSUME_ON_SUCCESS = true;
    public static final boolean DEFAULT_CONSUME_ON_FAILURE = true;

    public static final double DEFAULT_CONTRACT_CHANCE = 0.5D;
    public static final double DEFAULT_CONTRACT_BOSS_CHANCE = 0.0D;
    public static final boolean DEFAULT_CONTRACT_ALLOW_BOSS = false;
    public static final double DEFAULT_CONTRACT_MAX_HEALTH_FRACTION = 0.0D;
    public static final double DEFAULT_CONTRACT_BOSS_MAX_HEALTH_FRACTION = 0.0D;

    public static final double DEFAULT_ROYAL_CHANCE = 1.0D;
    public static final double DEFAULT_ROYAL_BOSS_CHANCE = 0.75D;
    public static final boolean DEFAULT_ROYAL_ALLOW_BOSS = true;
    public static final double DEFAULT_ROYAL_MAX_HEALTH_FRACTION = 0.3D;
    public static final double DEFAULT_ROYAL_BOSS_MAX_HEALTH_FRACTION = 0.0D;

    public static final boolean DEFAULT_REQUIRE_HEALTH_BELOW_PLAYER = true;
    public static final double DEFAULT_MAX_HEALTH_ABSOLUTE = -1.0D;

    public static final boolean DEFAULT_SEAL_REGEN_ENABLED = true;
    public static final int DEFAULT_SEAL_REGEN_INTERVAL_TICKS = 20;
    public static final double DEFAULT_SEAL_REGEN_AMOUNT = 1.0D;

    // 动态捕获概率：血量因子权重 / 接近度因子权重 / 两印上限 / 镇王印普通加成 / 准心最小显示
    public static final double DEFAULT_CHANCE_HEALTH_WEIGHT = 0.7D;
    public static final double DEFAULT_CHANCE_CLOSENESS_WEIGHT = 0.3D;
    public static final double DEFAULT_CONTRACT_MAX_CHANCE = 0.8D;
    public static final double DEFAULT_ROYAL_MAX_CHANCE = 0.9D;
    public static final double DEFAULT_ROYAL_NORMAL_BONUS = 0.2D;
    public static final double DEFAULT_MIN_DISPLAY_CHANCE = 0.0001D;
    public static final double DEFAULT_HEALTH_ADVANTAGE_BONUS = 0.15D;
    public static final boolean DEFAULT_VILLAGER_NEVER_OUT_OF_STOCK = true;
    public static final boolean DEFAULT_VILLAGER_PREVENT_DESPAWN = true;
    public static final boolean DEFAULT_VILLAGER_ANGER_ON_FAIL = true;
    public static final int DEFAULT_VILLAGER_ANGER_PRICE_PENALTY = 5;
    public static final boolean DEFAULT_CHAOS_ACTIVE_POSSESSION = true;
    public static final double DEFAULT_CHAOS_POSSESSION_RADIUS = 8.0D;
    public static final int DEFAULT_CHAOS_POSSESSION_DURATION = 600;
    public static final boolean DEFAULT_CHAOS_TRANSFER_OWNER = true;

    // ---------- [taming] 名单与消耗 ----------
    private static final ForgeConfigSpec.ConfigValue<String> TAMING_LIST_MODE = BUILDER
            .comment("Taming list, success chances, health requirements and seal consumption")
            .push("taming")
            .comment("How the list below is interpreted.",
                    "blacklist = everything is tameable EXCEPT the listed entity ids (default)",
                    "whitelist = ONLY the listed entity ids are tameable")
            .defineInList("listMode", DEFAULT_TAMING_LIST_MODE, List.of("blacklist", "whitelist"));

    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> TAMING_LIST = BUILDER
            .comment("Entity ids for the taming list, e.g. \"minecraft:warden\" or \"born_in_chaos_v1:*\".",
                    "A trailing \":*\" matches every entity of that namespace. An empty whitelist blocks all taming.")
            .defineListAllowEmpty("list", List.of(), Config::validateEntityPattern);

    private static final ForgeConfigSpec.BooleanValue TAMING_LIST_IGNORES_CREATIVE = BUILDER
            .comment("When true, creative-mode players bypass the taming list")
            .define("listIgnoresCreative", DEFAULT_TAMING_LIST_IGNORES_CREATIVE);

    private static final ForgeConfigSpec.BooleanValue CONSUME_ON_SUCCESS = BUILDER
            .comment("Consume one seal when taming succeeds (creative mode never consumes)")
            .define("consumeOnSuccess", DEFAULT_CONSUME_ON_SUCCESS);

    private static final ForgeConfigSpec.BooleanValue CONSUME_ON_FAILURE = BUILDER
            .comment("Consume one seal when the attempt fails (creative mode never consumes)")
            .define("consumeOnFailure", DEFAULT_CONSUME_ON_FAILURE);

    // ---------- [taming.dynamic] 动态捕获概率 ----------
    private static final ForgeConfigSpec.DoubleValue CHANCE_HEALTH_WEIGHT = BUILDER
            .comment("Dynamic taming chance",
                    "Weight of the 'lower target health' factor (0..1)")
            .push("dynamic")
            .defineInRange("healthWeight", DEFAULT_CHANCE_HEALTH_WEIGHT, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue CHANCE_CLOSENESS_WEIGHT = BUILDER
            .comment("Weight of the 'player max health vs target max health' factor (0..1)",
                    "healthWeight + closenessWeight are normalized, so only their ratio matters")
            .defineInRange("closenessWeight", DEFAULT_CHANCE_CLOSENESS_WEIGHT, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue CONTRACT_MAX_CHANCE = BUILDER
            .comment("Maximum dynamic chance of the Taming Contract Seal")
            .defineInRange("contractMaxChance", DEFAULT_CONTRACT_MAX_CHANCE, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue ROYAL_MAX_CHANCE = BUILDER
            .comment("Maximum dynamic chance of the Sovereign Seal against bosses")
            .defineInRange("royalMaxChance", DEFAULT_ROYAL_MAX_CHANCE, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue ROYAL_NORMAL_BONUS = BUILDER
            .comment("Flat chance bonus the Sovereign Seal gets against non-boss creatures (0.2 = +20%)")
            .defineInRange("royalNormalBonus", DEFAULT_ROYAL_NORMAL_BONUS, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue MIN_DISPLAY_CHANCE = BUILDER
            .comment("Smallest chance shown next to the crosshair (0.0001 = 0.01%)")
            .defineInRange("minDisplayChance", DEFAULT_MIN_DISPLAY_CHANCE, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue HEALTH_ADVANTAGE_BONUS = BUILDER
            .comment("Bonus chance added when the player's current health is above the target's (0.15 = +15 percentage points)",
                    "Scales with how much healthier the player is; still bounded by each seal's max chance")
            .defineInRange("healthAdvantageBonus", DEFAULT_HEALTH_ADVANTAGE_BONUS, 0.0D, 1.0D);

    // ---------- [taming.contract] 驯契印 ----------
    private static final ForgeConfigSpec.DoubleValue CONTRACT_CHANCE = BUILDER
            .pop()
            .comment("Taming Contract Seal")
            .push("contract")
            .comment("Success chance for normal mobs (0.5 = 50%)")
            .defineInRange("chance", DEFAULT_CONTRACT_CHANCE, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue CONTRACT_BOSS_CHANCE = BUILDER
            .comment("Success chance for bosses")
            .defineInRange("bossChance", DEFAULT_CONTRACT_BOSS_CHANCE, 0.0D, 1.0D);
    private static final ForgeConfigSpec.BooleanValue CONTRACT_ALLOW_BOSS = BUILDER
            .comment("Whether bosses can be tamed at all")
            .define("allowBoss", DEFAULT_CONTRACT_ALLOW_BOSS);
    private static final ForgeConfigSpec.BooleanValue CONTRACT_REQUIRE_HEALTH_BELOW_PLAYER = BUILDER
            .comment("Require the target to have less health than the player")
            .define("requireHealthBelowPlayer", DEFAULT_REQUIRE_HEALTH_BELOW_PLAYER);
    private static final ForgeConfigSpec.DoubleValue CONTRACT_MAX_HEALTH_FRACTION = BUILDER
            .comment("Also accept targets below this fraction of their max health (0 = disabled)")
            .defineInRange("maxHealthFraction", DEFAULT_CONTRACT_MAX_HEALTH_FRACTION, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue CONTRACT_BOSS_MAX_HEALTH_FRACTION = BUILDER
            .comment("Same as above but for bosses (0 = disabled)")
            .defineInRange("bossMaxHealthFraction", DEFAULT_CONTRACT_BOSS_MAX_HEALTH_FRACTION, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue CONTRACT_MAX_HEALTH_ABSOLUTE = BUILDER
            .comment("Also accept targets with less than this many health points (-1 = disabled)")
            .defineInRange("maxHealthAbsolute", DEFAULT_MAX_HEALTH_ABSOLUTE, -1.0D, 1.0e6D);

    // ---------- [taming.royal] 镇王印 ----------
    private static final ForgeConfigSpec.DoubleValue ROYAL_CHANCE = BUILDER
            .pop()
            .comment("Sovereign Seal")
            .push("royal")
            .comment("Success chance for normal mobs")
            .defineInRange("chance", DEFAULT_ROYAL_CHANCE, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue ROYAL_BOSS_CHANCE = BUILDER
            .comment("Success chance for bosses")
            .defineInRange("bossChance", DEFAULT_ROYAL_BOSS_CHANCE, 0.0D, 1.0D);
    private static final ForgeConfigSpec.BooleanValue ROYAL_ALLOW_BOSS = BUILDER
            .comment("Whether bosses can be tamed at all")
            .define("allowBoss", DEFAULT_ROYAL_ALLOW_BOSS);
    private static final ForgeConfigSpec.BooleanValue ROYAL_REQUIRE_HEALTH_BELOW_PLAYER = BUILDER
            .comment("Require the target to have less health than the player")
            .define("requireHealthBelowPlayer", DEFAULT_REQUIRE_HEALTH_BELOW_PLAYER);
    private static final ForgeConfigSpec.DoubleValue ROYAL_MAX_HEALTH_FRACTION = BUILDER
            .comment("Also accept targets below this fraction of their max health (0 = disabled)")
            .defineInRange("maxHealthFraction", DEFAULT_ROYAL_MAX_HEALTH_FRACTION, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue ROYAL_BOSS_MAX_HEALTH_FRACTION = BUILDER
            .comment("Same as above but for bosses (0 = disabled)")
            .defineInRange("bossMaxHealthFraction", DEFAULT_ROYAL_BOSS_MAX_HEALTH_FRACTION, 0.0D, 1.0D);
    private static final ForgeConfigSpec.DoubleValue ROYAL_MAX_HEALTH_ABSOLUTE = BUILDER
            .comment("Also accept targets with less than this many health points (-1 = disabled)")
            .defineInRange("maxHealthAbsolute", DEFAULT_MAX_HEALTH_ABSOLUTE, -1.0D, 1.0e6D);

    // ---------- [taming.villager] 村民 / 流浪商人 ----------
    private static final ForgeConfigSpec.BooleanValue VILLAGER_NEVER_OUT_OF_STOCK = BUILDER
            .pop()
            .push("villager")
            .comment("Tamed villagers and wandering traders never run out of stock")
            .define("neverOutOfStock", DEFAULT_VILLAGER_NEVER_OUT_OF_STOCK);
    private static final ForgeConfigSpec.BooleanValue VILLAGER_PREVENT_DESPAWN = BUILDER
            .comment("Tamed wandering traders never despawn")
            .define("preventTraderDespawn", DEFAULT_VILLAGER_PREVENT_DESPAWN);
    private static final ForgeConfigSpec.BooleanValue VILLAGER_ANGER_ON_FAIL = BUILDER
            .comment("A failed taming attempt angers villagers / wandering traders (raises prices)")
            .define("angerOnFail", DEFAULT_VILLAGER_ANGER_ON_FAIL);
    private static final ForgeConfigSpec.IntValue VILLAGER_ANGER_PRICE_PENALTY = BUILDER
            .comment("Price increase (in cost items) applied to every trade when taming fails")
            .defineInRange("angerPricePenalty", DEFAULT_VILLAGER_ANGER_PRICE_PENALTY, 0, 64);

    // ---------- [taming.chaos] 生于混沌：混沌恶灵附身 ----------
    private static final ForgeConfigSpec.BooleanValue CHAOS_ACTIVE_POSSESSION = BUILDER
            .pop()
            .push("chaos")
            .comment("A tamed Spirit of Chaos actively possesses your other tamed pets nearby")
            .define("activePossession", DEFAULT_CHAOS_ACTIVE_POSSESSION);
    private static final ForgeConfigSpec.DoubleValue CHAOS_POSSESSION_RADIUS = BUILDER
            .comment("Radius in blocks the tamed Spirit of Chaos searches for a pet to possess")
            .defineInRange("possessionRadius", DEFAULT_CHAOS_POSSESSION_RADIUS, 1.0D, 32.0D);
    private static final ForgeConfigSpec.IntValue CHAOS_POSSESSION_DURATION = BUILDER
            .comment("Duration in ticks of the Obsession effect applied to the possessed pet")
            .defineInRange("possessionDurationTicks", DEFAULT_CHAOS_POSSESSION_DURATION, 20, 72000);
    private static final ForgeConfigSpec.BooleanValue CHAOS_TRANSFER_OWNER = BUILDER
            .comment("The Spirit of Chaos born from a possessed pet inherits the pet's owner (stays tamed)")
            .define("transferOwnerOnDeath", DEFAULT_CHAOS_TRANSFER_OWNER);

    // ---------- [seal] 驯契生物 AI ----------
    private static final ForgeConfigSpec.DoubleValue PROTECT_RANGE = BUILDER
            .pop()
            .pop()
            .comment("Tamed creature AI")
            .push("seal")
            .comment("Distance in blocks a tamed creature will travel to defend its owner or join a fight")
            .defineInRange("protectRange", 32.0D, 4.0D, 128.0D);
    private static final ForgeConfigSpec.DoubleValue HOSTILE_RANGE = BUILDER
            .comment("Distance in blocks a tamed creature scans for hostile mobs")
            .defineInRange("hostileRange", 16.0D, 4.0D, 128.0D);
    private static final ForgeConfigSpec.DoubleValue FOLLOW_START_DISTANCE = BUILDER
            .comment("Start following the owner once farther than this many blocks")
            .defineInRange("followStartDistance", 10.0D, 2.0D, 64.0D);
    private static final ForgeConfigSpec.DoubleValue FOLLOW_STOP_DISTANCE = BUILDER
            .comment("Stop following once within this many blocks of the owner")
            .defineInRange("followStopDistance", 4.0D, 1.0D, 64.0D);
    private static final ForgeConfigSpec.DoubleValue TELEPORT_DISTANCE = BUILDER
            .comment("Teleport the pet next to its owner once farther than this many blocks")
            .defineInRange("teleportDistance", 32.0D, 8.0D, 256.0D);
    private static final ForgeConfigSpec.DoubleValue FOLLOW_SPEED = BUILDER
            .comment("Pathfinding speed multiplier while following the owner")
            .defineInRange("followSpeed", 1.0D, 0.1D, 5.0D);
    private static final ForgeConfigSpec.DoubleValue FOLLOW_SPRINT_SPEED = BUILDER
            .comment("Pathfinding speed multiplier when the owner is far away")
            .defineInRange("followSprintSpeed", 1.3D, 0.1D, 5.0D);
    private static final ForgeConfigSpec.DoubleValue FOLLOW_SPRINT_DISTANCE = BUILDER
            .comment("Distance in blocks beyond which followSprintSpeed is used")
            .defineInRange("followSprintDistance", 16.0D, 2.0D, 128.0D);
    private static final ForgeConfigSpec.IntValue WARDEN_RETALIATE_ANGER = BUILDER
            .comment("Anger a tamed Warden gains when its owner is attacked")
            .defineInRange("wardenRetaliateAnger", 80, 0, 150);
    private static final ForgeConfigSpec.IntValue WITCH_SUPPORT_COOLDOWN_TICKS = BUILDER
            .comment("Cooldown in ticks between two witch support throws")
            .defineInRange("witchSupportCooldownTicks", 60, 5, 1200);
    private static final ForgeConfigSpec.DoubleValue WITCH_SUPPORT_RANGE = BUILDER
            .comment("Distance in blocks a tamed witch throws support potions")
            .defineInRange("witchSupportRange", 16.0D, 4.0D, 64.0D);
    private static final ForgeConfigSpec.BooleanValue SEAL_INHERIT_ON_CONVERSION = BUILDER
            .comment("A converted mob (infected villager, drowned zombie, cured zombie villager, zombified piglin...)",
                    "inherits the owner of the source mob or of the mob that infected it")
            .define("inheritOwnerOnConversion", true);
    private static final ForgeConfigSpec.ConfigValue<String> SEAL_CONVERSION_CONFLICT = BUILDER
            .comment("What to do when the converted mob already belongs to a different player: override / keep")
            .define("conversionConflict", "override");
    private static final ForgeConfigSpec.BooleanValue SEAL_MODE_SWITCH = BUILDER
            .comment("Right-click a tamed creature with an empty hand to cycle its mode: follow / stay / wander")
            .define("modeSwitch", true);

    // ---------- [seal.regen] 驯服生物无目标回血 ----------
    private static final ForgeConfigSpec.BooleanValue SEAL_REGEN_ENABLED = BUILDER
            .comment("Tamed creature regeneration")
            .push("regen")
            .comment("A tamed creature with no attack target regenerates health")
            .define("enabled", DEFAULT_SEAL_REGEN_ENABLED);
    private static final ForgeConfigSpec.IntValue SEAL_REGEN_INTERVAL_TICKS = BUILDER
            .comment("Ticks between two regeneration ticks (20 = once per second)")
            .defineInRange("intervalTicks", DEFAULT_SEAL_REGEN_INTERVAL_TICKS, 1, 1200);
    private static final ForgeConfigSpec.DoubleValue SEAL_REGEN_AMOUNT = BUILDER
            .comment("Health restored per regeneration tick (0 disables healing)")
            .defineInRange("amount", DEFAULT_SEAL_REGEN_AMOUNT, 0.0D, 20.0D);

    // ---------- [summon] 召唤物主人继承 ----------
    private static final ForgeConfigSpec.DoubleValue SUMMON_MEMORY_RADIUS = BUILDER
            .pop()
            .pop()
            .comment("Owner inheritance for summoned children")
            .push("summon")
            .comment("Radius in blocks for the 'parent died, adopt its children' memory")
            .defineInRange("memoryRadius", 16.0D, 1.0D, 128.0D);
    private static final ForgeConfigSpec.DoubleValue SUMMON_MEMORY_SECONDS = BUILDER
            .comment("How long that memory is kept, in seconds (0 disables the memory)")
            .defineInRange("memorySeconds", 3.0D, 0.0D, 600.0D);
    private static final ForgeConfigSpec.DoubleValue GOETY_SERVANT_RADIUS = BUILDER
            .comment("Radius in blocks used to inherit ownership for Goety servants")
            .defineInRange("goetyServantRadius", 8.0D, 1.0D, 64.0D);
    private static final ForgeConfigSpec.DoubleValue ADOPT_NEARBY_RADIUS = BUILDER
            .comment("Radius in blocks used to adopt already-spawned children when taming succeeds")
            .defineInRange("adoptNearbyRadius", 24.0D, 1.0D, 128.0D);

    // ---------- [voidWorm] 虚空蠕虫 ----------
    private static final ForgeConfigSpec.BooleanValue VOID_WORM_SEGMENT_SYNC = BUILDER
            .pop()
            .comment("Alex's Mobs void worm segment syncing")
            .push("voidWorm")
            .comment("Seal every segment of a tamed void worm so split worms stay tamed")
            .define("segmentSync", true);
    private static final ForgeConfigSpec.DoubleValue VOID_WORM_SPLIT_RADIUS = BUILDER
            .comment("Fallback search radius in blocks for the owner of a freshly split void worm")
            .defineInRange("splitInheritRadius", 16.0D, 1.0D, 128.0D);
    private static final ForgeConfigSpec.DoubleValue VOID_WORM_SEGMENT_RADIUS = BUILDER
            .comment("Radius in blocks used to catch loose segments that fell out of the chain")
            .defineInRange("segmentScanRadius", 12.0D, 1.0D, 64.0D);

    // ---------- [items] 物品 ----------
    private static final ForgeConfigSpec.IntValue RING_CAPACITY = BUILDER
            .pop()
            .comment("Item tuning")
            .push("items")
            .comment("All Souls Ring capacity. Client and server must use the same value")
            .defineInRange("allSoulsRingCapacity", 10, 1, 54);
    private static final ForgeConfigSpec.IntValue REACH_BOUND_PETS = BUILDER
            .comment("All Souls Within Reach: how many pets can be bound to one item")
            .defineInRange("allSoulsReachBoundPets", 10, 1, 64);
    private static final ForgeConfigSpec.IntValue COMB_USE_TICKS = BUILDER
            .comment("Comb: ticks the comb must be used before it acts")
            .defineInRange("combUseTicks", 40, 1, 200);
    private static final ForgeConfigSpec.IntValue COMB_COOLDOWN_MIN_SECONDS = BUILDER
            .comment("Comb: minimum cooldown in seconds")
            .defineInRange("combCooldownMinSeconds", 300, 0, 86400);
    private static final ForgeConfigSpec.IntValue COMB_COOLDOWN_MAX_SECONDS = BUILDER
            .comment("Comb: maximum cooldown in seconds (clamped up to the minimum)")
            .defineInRange("combCooldownMaxSeconds", 600, 0, 86400);
    private static final ForgeConfigSpec.IntValue FRISBEE_FLY_TICKS = BUILDER
            .comment("Frisbee: ticks of flight before it starts to drop")
            .defineInRange("frisbeeFlyTicks", 60, 1, 600);
    private static final ForgeConfigSpec.IntValue FRISBEE_MAX_BOUNCES = BUILDER
            .comment("Frisbee: how many times it may bounce")
            .defineInRange("frisbeeMaxBounces", 6, 0, 64);
    private static final ForgeConfigSpec.IntValue FRISBEE_LIFE_SECONDS = BUILDER
            .comment("Frisbee: seconds before it despawns")
            .defineInRange("frisbeeLifeSeconds", 20, 1, 600);

    // ---------- [facilities] 方块设施 ----------
    private static final ForgeConfigSpec.IntValue PET_BED_SEARCH_RADIUS = BUILDER
            .pop()
            .comment("Blocks and pet facilities")
            .push("facilities")
            .comment("Pet bed: radius in blocks a pet searches for its bed")
            .defineInRange("petBedSearchRadius", 16, 1, 64);
    private static final ForgeConfigSpec.DoubleValue PET_BED_ENEMY_RADIUS = BUILDER
            .comment("Pet bed: a resting pet leaves the bed when an enemy is closer than this many blocks")
            .defineInRange("petBedEnemyRadius", 8.0D, 0.0D, 64.0D);
    private static final ForgeConfigSpec.IntValue FEEDER_FEED_INTERVAL_TICKS = BUILDER
            .comment("Chicken feeder: ticks between two feeding passes")
            .defineInRange("chickenFeederFeedIntervalTicks", 20, 1, 400);
    private static final ForgeConfigSpec.DoubleValue FEEDER_FEED_RADIUS = BUILDER
            .comment("Chicken feeder: radius in blocks chickens are fed")
            .defineInRange("chickenFeederFeedRadius", 1.0D, 0.5D, 8.0D);
    private static final ForgeConfigSpec.IntValue FEEDER_BABY_BOOST_TICKS = BUILDER
            .comment("Chicken feeder: extra growth ticks per feeding")
            .defineInRange("chickenFeederBabyBoostTicks", 200, 0, 24000);
    private static final ForgeConfigSpec.IntValue BOWL_ATTRACT_RADIUS = BUILDER
            .comment("Feeding bowl: radius in blocks animals are attracted from")
            .defineInRange("feedingBowlAttractRadius", 8, 1, 64);
    private static final ForgeConfigSpec.DoubleValue BOWL_CONTACT_RADIUS = BUILDER
            .comment("Feeding bowl: distance in blocks an animal must reach to eat")
            .defineInRange("feedingBowlContactRadius", 1.5D, 0.5D, 8.0D);

    // ---------- [guide] 三件指南 ----------
    public static final ForgeConfigSpec.BooleanValue GUIDE_ENABLED = BUILDER
            .pop()
            .comment("Three guide items: animal friendship / environmental protection / peaceful coexistence")
            .push("guide")
            .comment("Master switch for all guide items")
            .define("enabled", true);
    public static final ForgeConfigSpec.BooleanValue GUIDE_BLOCK_ANIMAL_DAMAGE = BUILDER
            .comment("Animal Friendship Guide: the carrier cannot damage animals")
            .define("blockDamageToAnimals", true);
    public static final ForgeConfigSpec.BooleanValue GUIDE_PREVENT_ANIMAL_HOSTILITY = BUILDER
            .comment("Animal Friendship Guide: animals (including hoglins) will not attack the carrier")
            .define("preventAnimalHostility", true);
    public static final ForgeConfigSpec.BooleanValue GUIDE_PREVENT_PET_DAMAGE_TO_ANIMALS = BUILDER
            .comment("Animal Friendship Guide: pets whose owner carries it will not damage animals (silent)")
            .define("preventPetDamageToAnimals", true);
    public static final ForgeConfigSpec.BooleanValue GUIDE_BLOCK_TAMED_GRIEFING = BUILDER
            .comment("Environmental Guide: a pet whose owner carries it will not destroy blocks")
            .define("blockTamedMobGriefing", true);
    public static final ForgeConfigSpec.BooleanValue GUIDE_SHOW_BLOCKED_HINT = BUILDER
            .comment("Show an action bar hint when a hit is blocked by the Animal Friendship Guide")
            .define("showBlockedHint", true);
    public static final ForgeConfigSpec.IntValue GUIDE_SCAN_INTERVAL_TICKS = BUILDER
            .comment("How often (ticks) the guide clears brain attack targets locked on the carrier")
            .defineInRange("scanIntervalTicks", 10, 1, 200);
    public static final ForgeConfigSpec.DoubleValue GUIDE_SCAN_RANGE = BUILDER
            .comment("Radius in blocks the guide scans around a carrier")
            .defineInRange("scanRange", 24.0D, 4.0D, 64.0D);
    public static final ForgeConfigSpec.BooleanValue WILD_HUNT_GUIDE_ENABLED = BUILDER
            .comment("Wild Hunt Guide: a carrier's pets gain damage and max health for each distinct enemy type they killed")
            .define("wildHuntEnabled", true);
    public static final ForgeConfigSpec.DoubleValue WILD_HUNT_DAMAGE_PER_TYPE = BUILDER
            .comment("Wild Hunt Guide: pet damage bonus per hunted enemy type (0.01 = +1%)")
            .defineInRange("wildHuntDamagePerType", 0.01D, 0.0D, 10.0D);
    public static final ForgeConfigSpec.DoubleValue WILD_HUNT_HEALTH_PER_TYPE = BUILDER
            .comment("Wild Hunt Guide: pet max health bonus per hunted enemy type (0.015 = +1.5%)")
            .defineInRange("wildHuntHealthPerType", 0.015D, 0.0D, 10.0D);

    // ---------- 根级键：保持老配置文件的路径不变 ----------
    public static final ForgeConfigSpec.BooleanValue DOMESTICATION_INNOVATION_COMPAT = BUILDER
            .pop()
            .comment("Treat creatures sealed by this mod as Domestication Innovation pets, so collar tags work on them")
            .define("domesticationInnovationCompat", true);

    public static final ForgeConfigSpec.BooleanValue PINK_BEACON_PET_RECALL = BUILDER
            .comment("When a following pet is too far from its owner, teleport it next to the nearest pink pet beacon instead of the owner")
            .define("pinkBeaconPetRecall", true);

    public static final ForgeConfigSpec.IntValue PINK_BEACON_PET_RECALL_RADIUS = BUILDER
            .comment("Search radius in blocks around the owner for a pink pet beacon")
            .defineInRange("pinkBeaconPetRecallRadius", 32, 8, 128);

    public static final ForgeConfigSpec.BooleanValue PET_KILLS_COUNT_FOR_OWNER = BUILDER
            .comment("Credit a pet's kill to its owner: vanilla statistics (minecraft.killed:<mob>, minecraft:mob_kills),",
                     "scoreboard kill counters, the kill-a-mob advancement criteria and FTB Quests kill tasks.",
                     "Loot tables (killed_by_player) and experience stay vanilla.")
            .define("petKillsCountForOwner", true);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    // ---------- 运行时快照（游戏逻辑只读这些） ----------
    public static String tamingListMode = DEFAULT_TAMING_LIST_MODE;
    public static List<? extends String> tamingList = List.of();
    public static boolean tamingListIgnoresCreative = DEFAULT_TAMING_LIST_IGNORES_CREATIVE;
    public static boolean tamingConsumeOnSuccess = DEFAULT_CONSUME_ON_SUCCESS;
    public static boolean tamingConsumeOnFailure = DEFAULT_CONSUME_ON_FAILURE;

    public static double contractChance = DEFAULT_CONTRACT_CHANCE;
    public static double contractBossChance = DEFAULT_CONTRACT_BOSS_CHANCE;
    public static boolean contractAllowBoss = DEFAULT_CONTRACT_ALLOW_BOSS;
    public static boolean contractRequireHealthBelowPlayer = DEFAULT_REQUIRE_HEALTH_BELOW_PLAYER;
    public static double contractMaxHealthFraction = DEFAULT_CONTRACT_MAX_HEALTH_FRACTION;
    public static double contractBossMaxHealthFraction = DEFAULT_CONTRACT_BOSS_MAX_HEALTH_FRACTION;
    public static double contractMaxHealthAbsolute = DEFAULT_MAX_HEALTH_ABSOLUTE;

    public static double royalChance = DEFAULT_ROYAL_CHANCE;
    public static double royalBossChance = DEFAULT_ROYAL_BOSS_CHANCE;
    public static boolean royalAllowBoss = DEFAULT_ROYAL_ALLOW_BOSS;
    public static boolean royalRequireHealthBelowPlayer = DEFAULT_REQUIRE_HEALTH_BELOW_PLAYER;
    public static double royalMaxHealthFraction = DEFAULT_ROYAL_MAX_HEALTH_FRACTION;
    public static double royalBossMaxHealthFraction = DEFAULT_ROYAL_BOSS_MAX_HEALTH_FRACTION;
    public static double royalMaxHealthAbsolute = DEFAULT_MAX_HEALTH_ABSOLUTE;

    public static double protectRange = 32.0D;
    public static double hostileRange = 16.0D;
    public static double followStartDistance = 10.0D;
    public static double followStopDistance = 4.0D;
    public static double teleportDistance = 32.0D;
    public static double followSpeed = 1.0D;
    public static double followSprintSpeed = 1.3D;
    public static double followSprintDistance = 16.0D;
    public static boolean sealInheritOwnerOnConversion = true;
    public static String sealConversionConflict = "override";
    public static boolean sealModeSwitch = true;
    public static boolean sealRegenEnabled = DEFAULT_SEAL_REGEN_ENABLED;
    public static int sealRegenIntervalTicks = DEFAULT_SEAL_REGEN_INTERVAL_TICKS;
    public static double sealRegenAmount = DEFAULT_SEAL_REGEN_AMOUNT;

    public static double chanceHealthWeight = DEFAULT_CHANCE_HEALTH_WEIGHT;
    public static double chanceClosenessWeight = DEFAULT_CHANCE_CLOSENESS_WEIGHT;
    public static double contractMaxChance = DEFAULT_CONTRACT_MAX_CHANCE;
    public static double royalMaxChance = DEFAULT_ROYAL_MAX_CHANCE;
    public static double royalNormalBonus = DEFAULT_ROYAL_NORMAL_BONUS;
    public static double minDisplayChance = DEFAULT_MIN_DISPLAY_CHANCE;
    public static double healthAdvantageBonus = DEFAULT_HEALTH_ADVANTAGE_BONUS;

    public static boolean villagerNeverOutOfStock = DEFAULT_VILLAGER_NEVER_OUT_OF_STOCK;
    public static boolean villagerPreventDespawn = DEFAULT_VILLAGER_PREVENT_DESPAWN;
    public static boolean villagerAngerOnFail = DEFAULT_VILLAGER_ANGER_ON_FAIL;
    public static int villagerAngerPricePenalty = DEFAULT_VILLAGER_ANGER_PRICE_PENALTY;

    public static boolean chaosActivePossession = DEFAULT_CHAOS_ACTIVE_POSSESSION;
    public static double chaosPossessionRadius = DEFAULT_CHAOS_POSSESSION_RADIUS;
    public static int chaosPossessionDurationTicks = DEFAULT_CHAOS_POSSESSION_DURATION;
    public static boolean chaosTransferOwner = DEFAULT_CHAOS_TRANSFER_OWNER;
    public static int wardenRetaliateAnger = 80;
    public static int witchSupportCooldownTicks = 60;
    public static double witchSupportRange = 16.0D;

    public static double summonMemoryRadius = 16.0D;
    public static double summonMemorySeconds = 3.0D;
    public static double goetyServantRadius = 8.0D;
    public static double adoptNearbyRadius = 24.0D;

    public static boolean voidWormSegmentSync = true;
    public static double voidWormSplitInheritRadius = 16.0D;
    public static double voidWormSegmentScanRadius = 12.0D;

    public static int allSoulsRingCapacity = 10;
    public static int allSoulsReachBoundPets = 10;
    public static int combUseTicks = 40;
    public static int combCooldownMinSeconds = 300;
    public static int combCooldownMaxSeconds = 600;
    public static int frisbeeFlyTicks = 60;
    public static int frisbeeMaxBounces = 6;
    public static int frisbeeLifeSeconds = 20;

    public static int petBedSearchRadius = 16;
    public static double petBedEnemyRadius = 8.0D;
    public static int chickenFeederFeedIntervalTicks = 20;
    public static double chickenFeederFeedRadius = 1.0D;
    public static int chickenFeederBabyBoostTicks = 200;
    public static int feedingBowlAttractRadius = 8;
    public static double feedingBowlContactRadius = 1.5D;

    public static boolean guideEnabled = true;
    public static boolean guideBlockDamageToAnimals = true;
    public static boolean guidePreventAnimalHostility = true;
    public static boolean guidePreventPetDamageToAnimals = true;
    public static boolean guideBlockTamedMobGriefing = true;
    public static boolean guideShowBlockedHint = true;
    public static int guideScanIntervalTicks = 10;
    public static double guideScanRange = 24.0D;
    public static boolean wildHuntGuideEnabled = true;
    public static double wildHuntDamagePerType = 0.01D;
    public static double wildHuntHealthPerType = 0.015D;

    public static boolean pinkBeaconPetRecall = true;
    public static int pinkBeaconPetRecallRadius = 32;
    public static boolean domesticationInnovationCompat = true;
    public static boolean petKillsCountForOwner = true;

    /** 名单条目：实体 id，或 {@code namespace:*}。 */
    private static boolean validateEntityPattern(final Object obj) {
        if (!(obj instanceof final String raw)) {
            return false;
        }
        String value = raw.trim();
        int split = value.indexOf(':');
        if (split <= 0 || split == value.length() - 1) {
            return false;
        }
        String namespace = value.substring(0, split);
        String path = value.substring(split + 1);
        if (!ResourceLocation.isValidNamespace(namespace)) {
            return false;
        }
        return "*".equals(path) || ResourceLocation.isValidPath(path);
    }

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        try {
            tamingListMode = normalizeMode(TAMING_LIST_MODE.get());
            tamingList = List.copyOf(TAMING_LIST.get());
            tamingListIgnoresCreative = TAMING_LIST_IGNORES_CREATIVE.get();
            tamingConsumeOnSuccess = CONSUME_ON_SUCCESS.get();
            tamingConsumeOnFailure = CONSUME_ON_FAILURE.get();

            contractChance = CONTRACT_CHANCE.get();
            contractBossChance = CONTRACT_BOSS_CHANCE.get();
            contractAllowBoss = CONTRACT_ALLOW_BOSS.get();
            contractRequireHealthBelowPlayer = CONTRACT_REQUIRE_HEALTH_BELOW_PLAYER.get();
            contractMaxHealthFraction = CONTRACT_MAX_HEALTH_FRACTION.get();
            contractBossMaxHealthFraction = CONTRACT_BOSS_MAX_HEALTH_FRACTION.get();
            contractMaxHealthAbsolute = CONTRACT_MAX_HEALTH_ABSOLUTE.get();

            royalChance = ROYAL_CHANCE.get();
            royalBossChance = ROYAL_BOSS_CHANCE.get();
            royalAllowBoss = ROYAL_ALLOW_BOSS.get();
            royalRequireHealthBelowPlayer = ROYAL_REQUIRE_HEALTH_BELOW_PLAYER.get();
            royalMaxHealthFraction = ROYAL_MAX_HEALTH_FRACTION.get();
            royalBossMaxHealthFraction = ROYAL_BOSS_MAX_HEALTH_FRACTION.get();
            royalMaxHealthAbsolute = ROYAL_MAX_HEALTH_ABSOLUTE.get();

            protectRange = PROTECT_RANGE.get();
            hostileRange = HOSTILE_RANGE.get();
            followStartDistance = FOLLOW_START_DISTANCE.get();
            followStopDistance = FOLLOW_STOP_DISTANCE.get();
            teleportDistance = TELEPORT_DISTANCE.get();
            followSpeed = FOLLOW_SPEED.get();
            followSprintSpeed = FOLLOW_SPRINT_SPEED.get();
            followSprintDistance = FOLLOW_SPRINT_DISTANCE.get();
            sealInheritOwnerOnConversion = SEAL_INHERIT_ON_CONVERSION.get();
            sealConversionConflict = normalizeConflict(SEAL_CONVERSION_CONFLICT.get());
            sealModeSwitch = SEAL_MODE_SWITCH.get();
            sealRegenEnabled = SEAL_REGEN_ENABLED.get();
            sealRegenIntervalTicks = SEAL_REGEN_INTERVAL_TICKS.get();
            sealRegenAmount = SEAL_REGEN_AMOUNT.get();

            chanceHealthWeight = CHANCE_HEALTH_WEIGHT.get();
            chanceClosenessWeight = CHANCE_CLOSENESS_WEIGHT.get();
            contractMaxChance = CONTRACT_MAX_CHANCE.get();
            royalMaxChance = ROYAL_MAX_CHANCE.get();
            royalNormalBonus = ROYAL_NORMAL_BONUS.get();
            minDisplayChance = MIN_DISPLAY_CHANCE.get();
            healthAdvantageBonus = HEALTH_ADVANTAGE_BONUS.get();

            villagerNeverOutOfStock = VILLAGER_NEVER_OUT_OF_STOCK.get();
            villagerPreventDespawn = VILLAGER_PREVENT_DESPAWN.get();
            villagerAngerOnFail = VILLAGER_ANGER_ON_FAIL.get();
            villagerAngerPricePenalty = VILLAGER_ANGER_PRICE_PENALTY.get();

            chaosActivePossession = CHAOS_ACTIVE_POSSESSION.get();
            chaosPossessionRadius = CHAOS_POSSESSION_RADIUS.get();
            chaosPossessionDurationTicks = CHAOS_POSSESSION_DURATION.get();
            chaosTransferOwner = CHAOS_TRANSFER_OWNER.get();
            wardenRetaliateAnger = WARDEN_RETALIATE_ANGER.get();
            witchSupportCooldownTicks = WITCH_SUPPORT_COOLDOWN_TICKS.get();
            witchSupportRange = WITCH_SUPPORT_RANGE.get();

            summonMemoryRadius = SUMMON_MEMORY_RADIUS.get();
            summonMemorySeconds = SUMMON_MEMORY_SECONDS.get();
            goetyServantRadius = GOETY_SERVANT_RADIUS.get();
            adoptNearbyRadius = ADOPT_NEARBY_RADIUS.get();

            voidWormSegmentSync = VOID_WORM_SEGMENT_SYNC.get();
            voidWormSplitInheritRadius = VOID_WORM_SPLIT_RADIUS.get();
            voidWormSegmentScanRadius = VOID_WORM_SEGMENT_RADIUS.get();

            allSoulsRingCapacity = RING_CAPACITY.get();
            allSoulsReachBoundPets = REACH_BOUND_PETS.get();
            combUseTicks = COMB_USE_TICKS.get();
            combCooldownMinSeconds = COMB_COOLDOWN_MIN_SECONDS.get();
            combCooldownMaxSeconds = Math.max(combCooldownMinSeconds, COMB_COOLDOWN_MAX_SECONDS.get());
            frisbeeFlyTicks = FRISBEE_FLY_TICKS.get();
            frisbeeMaxBounces = FRISBEE_MAX_BOUNCES.get();
            frisbeeLifeSeconds = FRISBEE_LIFE_SECONDS.get();

            petBedSearchRadius = PET_BED_SEARCH_RADIUS.get();
            petBedEnemyRadius = PET_BED_ENEMY_RADIUS.get();
            chickenFeederFeedIntervalTicks = FEEDER_FEED_INTERVAL_TICKS.get();
            chickenFeederFeedRadius = FEEDER_FEED_RADIUS.get();
            chickenFeederBabyBoostTicks = FEEDER_BABY_BOOST_TICKS.get();
            feedingBowlAttractRadius = BOWL_ATTRACT_RADIUS.get();
            feedingBowlContactRadius = BOWL_CONTACT_RADIUS.get();

            pinkBeaconPetRecall = PINK_BEACON_PET_RECALL.get();
            pinkBeaconPetRecallRadius = PINK_BEACON_PET_RECALL_RADIUS.get();
            domesticationInnovationCompat = DOMESTICATION_INNOVATION_COMPAT.get();
            petKillsCountForOwner = PET_KILLS_COUNT_FOR_OWNER.get();

            guideEnabled = GUIDE_ENABLED.get();
            guideBlockDamageToAnimals = GUIDE_BLOCK_ANIMAL_DAMAGE.get();
            guidePreventAnimalHostility = GUIDE_PREVENT_ANIMAL_HOSTILITY.get();
            guidePreventPetDamageToAnimals = GUIDE_PREVENT_PET_DAMAGE_TO_ANIMALS.get();
            guideBlockTamedMobGriefing = GUIDE_BLOCK_TAMED_GRIEFING.get();
            guideShowBlockedHint = GUIDE_SHOW_BLOCKED_HINT.get();
            guideScanIntervalTicks = GUIDE_SCAN_INTERVAL_TICKS.get();
            guideScanRange = GUIDE_SCAN_RANGE.get();
            wildHuntGuideEnabled = WILD_HUNT_GUIDE_ENABLED.get();
            wildHuntDamagePerType = WILD_HUNT_DAMAGE_PER_TYPE.get();
            wildHuntHealthPerType = WILD_HUNT_HEALTH_PER_TYPE.get();
        } catch (RuntimeException ex) {
            LOGGER.error("Failed to read all_things_have_spirits config, falling back to defaults", ex);
            resetToDefaults();
            return;
        }
        logSummary();
    }

    /** 把全部快照字段恢复成默认值；配置读取失败时兜底，测试里改完也会复原。 */
    public static void resetToDefaults() {
        tamingListMode = DEFAULT_TAMING_LIST_MODE;
        tamingList = List.of();
        tamingListIgnoresCreative = DEFAULT_TAMING_LIST_IGNORES_CREATIVE;
        tamingConsumeOnSuccess = DEFAULT_CONSUME_ON_SUCCESS;
        tamingConsumeOnFailure = DEFAULT_CONSUME_ON_FAILURE;

        contractChance = DEFAULT_CONTRACT_CHANCE;
        contractBossChance = DEFAULT_CONTRACT_BOSS_CHANCE;
        contractAllowBoss = DEFAULT_CONTRACT_ALLOW_BOSS;
        contractRequireHealthBelowPlayer = DEFAULT_REQUIRE_HEALTH_BELOW_PLAYER;
        contractMaxHealthFraction = DEFAULT_CONTRACT_MAX_HEALTH_FRACTION;
        contractBossMaxHealthFraction = DEFAULT_CONTRACT_BOSS_MAX_HEALTH_FRACTION;
        contractMaxHealthAbsolute = DEFAULT_MAX_HEALTH_ABSOLUTE;

        royalChance = DEFAULT_ROYAL_CHANCE;
        royalBossChance = DEFAULT_ROYAL_BOSS_CHANCE;
        royalAllowBoss = DEFAULT_ROYAL_ALLOW_BOSS;
        royalRequireHealthBelowPlayer = DEFAULT_REQUIRE_HEALTH_BELOW_PLAYER;
        royalMaxHealthFraction = DEFAULT_ROYAL_MAX_HEALTH_FRACTION;
        royalBossMaxHealthFraction = DEFAULT_ROYAL_BOSS_MAX_HEALTH_FRACTION;
        royalMaxHealthAbsolute = DEFAULT_MAX_HEALTH_ABSOLUTE;

        protectRange = 32.0D;
        hostileRange = 16.0D;
        followStartDistance = 10.0D;
        followStopDistance = 4.0D;
        teleportDistance = 32.0D;
        followSpeed = 1.0D;
        followSprintSpeed = 1.3D;
        followSprintDistance = 16.0D;
        sealInheritOwnerOnConversion = true;
        sealConversionConflict = "override";
        sealModeSwitch = true;
        sealRegenEnabled = DEFAULT_SEAL_REGEN_ENABLED;
        sealRegenIntervalTicks = DEFAULT_SEAL_REGEN_INTERVAL_TICKS;
sealRegenAmount = DEFAULT_SEAL_REGEN_AMOUNT;

        chanceHealthWeight = DEFAULT_CHANCE_HEALTH_WEIGHT;
        chanceClosenessWeight = DEFAULT_CHANCE_CLOSENESS_WEIGHT;
        contractMaxChance = DEFAULT_CONTRACT_MAX_CHANCE;
        royalMaxChance = DEFAULT_ROYAL_MAX_CHANCE;
        royalNormalBonus = DEFAULT_ROYAL_NORMAL_BONUS;
minDisplayChance = DEFAULT_MIN_DISPLAY_CHANCE;
        healthAdvantageBonus = DEFAULT_HEALTH_ADVANTAGE_BONUS;

        villagerNeverOutOfStock = DEFAULT_VILLAGER_NEVER_OUT_OF_STOCK;
        villagerPreventDespawn = DEFAULT_VILLAGER_PREVENT_DESPAWN;
        villagerAngerOnFail = DEFAULT_VILLAGER_ANGER_ON_FAIL;
        villagerAngerPricePenalty = DEFAULT_VILLAGER_ANGER_PRICE_PENALTY;

        chaosActivePossession = DEFAULT_CHAOS_ACTIVE_POSSESSION;
        chaosPossessionRadius = DEFAULT_CHAOS_POSSESSION_RADIUS;
        chaosPossessionDurationTicks = DEFAULT_CHAOS_POSSESSION_DURATION;
        chaosTransferOwner = DEFAULT_CHAOS_TRANSFER_OWNER;
        wardenRetaliateAnger = 80;
        witchSupportCooldownTicks = 60;
        witchSupportRange = 16.0D;

        summonMemoryRadius = 16.0D;
        summonMemorySeconds = 3.0D;
        goetyServantRadius = 8.0D;
        adoptNearbyRadius = 24.0D;

        voidWormSegmentSync = true;
        voidWormSplitInheritRadius = 16.0D;
        voidWormSegmentScanRadius = 12.0D;

        allSoulsRingCapacity = 10;
        allSoulsReachBoundPets = 10;
        combUseTicks = 40;
        combCooldownMinSeconds = 300;
        combCooldownMaxSeconds = 600;
        frisbeeFlyTicks = 60;
        frisbeeMaxBounces = 6;
        frisbeeLifeSeconds = 20;

        petBedSearchRadius = 16;
        petBedEnemyRadius = 8.0D;
        chickenFeederFeedIntervalTicks = 20;
        chickenFeederFeedRadius = 1.0D;
        chickenFeederBabyBoostTicks = 200;
        feedingBowlAttractRadius = 8;
        feedingBowlContactRadius = 1.5D;

        pinkBeaconPetRecall = true;
        pinkBeaconPetRecallRadius = 32;
        domesticationInnovationCompat = true;
        petKillsCountForOwner = true;

        guideEnabled = true;
        guideBlockDamageToAnimals = true;
        guidePreventAnimalHostility = true;
        guidePreventPetDamageToAnimals = true;
        guideBlockTamedMobGriefing = true;
        guideShowBlockedHint = true;
        guideScanIntervalTicks = 10;
        guideScanRange = 24.0D;
        wildHuntGuideEnabled = true;
        wildHuntDamagePerType = 0.01D;
        wildHuntHealthPerType = 0.015D;
    }

    private static String normalizeConflict(@Nullable String raw) {
        String value = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        return "keep".equals(value) ? "keep" : "override";
    }

    private static String normalizeMode(@Nullable String raw) {
        String value = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        return "whitelist".equals(value) ? "whitelist" : DEFAULT_TAMING_LIST_MODE;
    }

    private static void logSummary() {
        LOGGER.info("Taming list: mode={} entries={}", tamingListMode, tamingList.size());
        if ("whitelist".equals(tamingListMode) && tamingList.isEmpty()) {
            LOGGER.warn("Taming list mode is whitelist but the list is empty: nothing can be tamed");
        }
        LOGGER.info("Taming Contract Seal: chance={} bossChance={} allowBoss={} health(belowPlayer={}, fraction={}, bossFraction={}, absolute={})",
                contractChance, contractBossChance, contractAllowBoss,
                contractRequireHealthBelowPlayer, contractMaxHealthFraction, contractBossMaxHealthFraction,
                contractMaxHealthAbsolute);
        LOGGER.info("Sovereign Seal: chance={} bossChance={} allowBoss={} health(belowPlayer={}, fraction={}, bossFraction={}, absolute={})",
                royalChance, royalBossChance, royalAllowBoss,
                royalRequireHealthBelowPlayer, royalMaxHealthFraction, royalBossMaxHealthFraction,
                royalMaxHealthAbsolute);
        LOGGER.info("Tamed pet regeneration: enabled={} intervalTicks={} amount={}",
                sealRegenEnabled, sealRegenIntervalTicks, sealRegenAmount);
    }
}
