package org.example.java.all_things_have_spirits.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;

/**
 * FTB Quests 的「击杀任务」（{@code KillTask}）打通。
 * <p>该任务的判定在 {@code FTBQuestsEventHandler#playerKill} 里，只认
 * {@code source.getEntity() instanceof ServerPlayer}；宠物击杀时「直接击杀者」是宠物，
 * 所以任务永远不动，即使玩家自己的统计里已经把这次击杀记上了。这里在宠物击杀时
 * 反射地把进度直接记到主人的队伍数据上，跟 FTB 自己的循环保持一致：</p>
 * <ol>
 *   <li>{@code ServerQuestFile.INSTANCE.collect(KillTask.class)}</li>
 *   <li>{@code getOrCreateTeamData(owner)}</li>
 *   <li>逐个检查 {@code progress < maxProgress} 且 {@code canStartTasks(task.getQuest())}</li>
 *   <li>{@code task.kill(teamData, victim)}</li>
 * </ol>
 * <p>全部反射、全部 try/catch：没装 FTB Quests 或它的内部结构改名时静默跳过，
 * 只影响「击杀任务」，不影响统计与成就。任务列表按 100 tick 缓存，避免每次击杀都遍历整个任务文件。</p>
 */
public final class FtbQuestsCompat {
    private static final String SERVER_QUEST_FILE = "dev.ftb.mods.ftbquests.quest.ServerQuestFile";
    private static final String KILL_TASK = "dev.ftb.mods.ftbquests.quest.task.KillTask";
    private static final String TEAM_DATA = "dev.ftb.mods.ftbquests.quest.TeamData";
    private static final String TASK = "dev.ftb.mods.ftbquests.quest.task.Task";
    private static final String QUEST = "dev.ftb.mods.ftbquests.quest.Quest";

    private static final long CACHE_NANOS = 5_000_000_000L;

    private static boolean initialized;
    private static boolean available;

    private static Class<?> killTaskClass;
    private static Field instanceField;
    private static Method collectMethod;
    private static Method getOrCreateTeamDataMethod;
    private static Method killMethod;
    private static Method getProgressMethod;
    private static Method canStartTasksMethod;
    private static Method getMaxProgressMethod;
    private static Method getQuestMethod;

    private static Object cachedFile;
    private static List<?> cachedTasks = Collections.emptyList();
    private static long cachedAt = Long.MIN_VALUE / 2;

    private FtbQuestsCompat() {
    }

    private static boolean init() {
        if (initialized) {
            return available;
        }
        initialized = true;
        try {
            Class<?> fileClass = Class.forName(SERVER_QUEST_FILE);
            killTaskClass = Class.forName(KILL_TASK);
            Class<?> teamDataClass = Class.forName(TEAM_DATA);
            Class<?> taskClass = Class.forName(TASK);
            Class<?> questClass = Class.forName(QUEST);

            instanceField = fileClass.getField("INSTANCE");
            collectMethod = fileClass.getMethod("collect", Class.class);
            getOrCreateTeamDataMethod = fileClass.getMethod("getOrCreateTeamData", Entity.class);
            killMethod = killTaskClass.getMethod("kill", teamDataClass, LivingEntity.class);
            getProgressMethod = teamDataClass.getMethod("getProgress", taskClass);
            canStartTasksMethod = teamDataClass.getMethod("canStartTasks", questClass);
            getMaxProgressMethod = taskClass.getMethod("getMaxProgress");
            getQuestMethod = taskClass.getMethod("getQuest");
            available = true;
        } catch (Throwable t) {
            available = false;
        }
        return available;
    }

    /** 宠物击杀时把这次击杀算进主人的 FTB Quests 击杀任务；未安装 / 结构不符时静默跳过。 */
    public static void creditKillTask(ServerPlayer owner, LivingEntity victim) {
        if (owner == null || victim == null || !init()) {
            return;
        }
        try {
            Object file = instanceField.get(null);
            if (file == null) {
                return;
            }
            List<?> tasks = killTasks(file);
            if (tasks.isEmpty()) {
                return;
            }
            Object teamData = getOrCreateTeamDataMethod.invoke(file, owner);
            if (teamData == null) {
                return;
            }
            for (Object task : tasks) {
                try {
                    long max = (long) getMaxProgressMethod.invoke(task);
                    long progress = (long) getProgressMethod.invoke(teamData, task);
                    if (progress >= max) {
                        continue;
                    }
                    if (!(boolean) canStartTasksMethod.invoke(teamData, getQuestMethod.invoke(task))) {
                        continue;
                    }
                    killMethod.invoke(task, teamData, victim);
                } catch (Throwable ignored) {
                    // 单个任务出错不影响其它任务
                }
            }
        } catch (Throwable ignored) {
            // 任务文件未加载 / 正在重载
        }
    }

    /** 击杀任务列表：任务文件换实例或缓存过期时重算。 */
    private static List<?> killTasks(Object file) {
        long now = System.nanoTime();
        if (file == cachedFile && now - cachedAt < CACHE_NANOS) {
            return cachedTasks;
        }
        try {
            if (!(collectMethod.invoke(file, killTaskClass) instanceof List<?> list)) {
                return Collections.emptyList();
            }
            cachedFile = file;
            cachedTasks = list;
            cachedAt = now;
            return cachedTasks;
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }
}
