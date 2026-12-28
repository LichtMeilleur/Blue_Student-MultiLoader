package com.licht_meilleur.blue_student.ai_archive.combat.hate;

import com.licht_meilleur.blue_student.ai_archive.debug.StudentAiDebug;
import com.licht_meilleur.blue_student.ai_archive.combat.hate.adapter.DefaultHateAdapter;
import com.licht_meilleur.blue_student.ai_archive.combat.hate.adapter.HateTargetAdapter;
import com.licht_meilleur.blue_student.ai_archive.combat.hate.adapter.WardenHateAdapter;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.StudentId;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class EnemyHateManager {

    private EnemyHateManager() {
    }

    /*
     * デバッグログ。
     */
    private static final boolean DEBUG_HATE =
            true;

    /*
     * ヘイト対象として有効な距離。
     */
    private static final double MAX_HATE_DISTANCE =
            32.0D;

    /*
     * ヘイト再評価間隔。
     */
    private static final int UPDATE_INTERVAL =
            5;

    /*
     * ターゲット交代後の最低維持時間。
     */
    private static final long TARGET_SWITCH_INTERVAL =
            60L;

    /*
     * 現在のターゲットより
     * どれだけヘイトが高ければ交代するか。
     */
    private static final double SWITCH_THRESHOLD =
            1.0D;

    /*
     * 敵視を引き受けるために必要な
     * 最低ヘイト。
     */
    private static final double MIN_SWITCH_HATE =
            2.0D;

    /*
     * ディメンションごとに管理する。
     *
     * 敵のEntity UUID
     *     ↓
     * その敵が保持するヘイトデータ
     */
    private static final Map<
            ServerLevel,
            Map<UUID, EnemyHateData>
            > WORLD_DATA = new WeakHashMap<>();

    /*
     * 専用Adapterを先に確認する。
     */
    private static final List<HateTargetAdapter>
            ADAPTERS = new ArrayList<>();

    static {

        ADAPTERS.add(
                new WardenHateAdapter()
        );

        ADAPTERS.add(
                new DefaultHateAdapter()
        );
    }

    /*
     * MOD連携用。
     */
    public static void registerAdapter(
            HateTargetAdapter adapter
    ) {

        ADAPTERS.add(0, adapter);
    }

    private static Map<UUID, EnemyHateData>
    getWorldData(ServerLevel level) {

        return WORLD_DATA.computeIfAbsent(

                level,

                ignored -> new HashMap<>()
        );
    }

    private static EnemyHateData getOrCreate(
            ServerLevel level,
            Mob enemy
    ) {

        return getWorldData(level)
                .computeIfAbsent(

                        enemy.getUUID(),

                        ignored ->
                                new EnemyHateData()
                );
    }

    @Nullable
    public static EnemyHateData getData(
            LivingEntity enemy
    ) {

        if (!(enemy.level()
                instanceof ServerLevel level)) {

            return null;
        }

        Map<UUID, EnemyHateData> data =
                WORLD_DATA.get(level);

        if (data == null) {

            return null;
        }

        return data.get(
                enemy.getUUID()
        );
    }

    /*
     * 攻撃命中イベントから呼び出す。
     */
    public static void onDamage(

            LivingEntity victim,

            DamageSource damageSource,

            float damage
    ) {

        if (damage <= 0.0F) {

            return;
        }

        if (!(victim.level()
                instanceof ServerLevel level)) {

            return;
        }

        /*
         * 敵対Mobのみを対象とする。
         *
         * プレイヤーや生徒に
         * ヘイトデバフを付けない。
         */
        if (!(victim instanceof Monster enemy)) {

            return;
        }

        if (!enemy.isAlive()) {

            return;
        }

        LivingEntity attacker =
                resolveAttacker(damageSource);

        if (attacker == null
                || !attacker.isAlive()
                || attacker.level() != level
                || attacker == victim) {

            return;
        }

        HateSource source =
                HateSource.from(attacker);

        if (source == null) {

            return;
        }

        if (!isValidActor(attacker)) {

            return;
        }

        EnemyHateData data =
                getOrCreate(level, enemy);

        long now = level.getGameTime();

        boolean added = data.addHit(

                source,

                attacker.getUUID(),

                now
        );

        if (added && DEBUG_HATE) {

            StudentAiDebug.log(
        StudentAiDebug.HATE,
        "[HATE] "

                            + enemy.getName().getString()

                            + " <- "

                            + source.type()

                            + ":"

                            + source.id()

                            + " level="

                            + data.getHateLevel(source)
            );
        }


    }

    /*
     * 直接攻撃・飛翔物の攻撃者を取得。
     */
    @Nullable
    private static LivingEntity resolveAttacker(
            DamageSource source
    ) {

        Entity attacker =
                source.getEntity();

        if (attacker instanceof LivingEntity living) {

            return living;
        }

        if (source.getDirectEntity()
                instanceof Projectile projectile) {

            Entity owner =
                    projectile.getOwner();

            if (owner instanceof LivingEntity living) {

                return living;
            }
        }

        return null;
    }

    /*
     * ホシノなどの強制挑発。
     */
    public static void applyTaunt(

            Mob enemy,

            AbstractStudentEntity student,

            int durationTicks
    ) {

        if (!(enemy.level()
                instanceof ServerLevel level)) {

            return;
        }

        if (!enemy.isAlive()

                || !student.isAlive()

                || student.level() != level

                || !isValidActor(student)) {

            return;
        }

        EnemyHateData data =
                getOrCreate(level, enemy);

        data.applyTaunt(

                HateSource.student(
                        student.getStudentId()
                ),

                student.getUUID(),

                level.getGameTime(),

                durationTicks
        );
    }

    /*
     * サーバーtickイベントから呼び出す。
     */
    public static void tickServer(
            MinecraftServer server
    ) {

        for (ServerLevel level : server.getAllLevels()) {

            if (level.getGameTime()
                    % UPDATE_INTERVAL != 0L) {

                continue;
            }

            tickLevel(level);
        }
    }

    private static void tickLevel(
            ServerLevel level
    ) {

        Map<UUID, EnemyHateData> entries =
                WORLD_DATA.get(level);

        if (entries == null
                || entries.isEmpty()) {

            return;
        }

        long now =
                level.getGameTime();

        var iterator =
                entries.entrySet().iterator();

        while (iterator.hasNext()) {

            var entry =
                    iterator.next();

            Entity entity =
                    level.getEntity(
                            entry.getKey()
                    );

            /*
             * 死亡・アンロード・消滅した敵を除外。
             */
            if (!(entity instanceof Mob enemy)
                    || !enemy.isAlive()
                    || enemy.isRemoved()) {

                iterator.remove();

                continue;
            }

            EnemyHateData data =
                    entry.getValue();

            data.tick(now);

            cleanupInvalidActors(

                    level,

                    enemy,

                    data
            );

            if (data.isEmpty(now)) {

                iterator.remove();

                continue;
            }

            updateTarget(

                    level,

                    enemy,

                    data,

                    now
            );
        }

        if (entries.isEmpty()) {

            WORLD_DATA.remove(level);
        }
    }

    private static void cleanupInvalidActors(

            ServerLevel level,

            Mob enemy,

            EnemyHateData data
    ) {

        for (var entry :
                data.getDebuffsView().entrySet()) {

            HateDebuff debuff =
                    entry.getValue();

            LivingEntity actor =
                    resolveActor(

                            level,

                            debuff.getEntityUuid(),

                            entry.getKey()
                    );

            if (!isValidHateTarget(enemy, actor)) {

                data.remove(
                        entry.getKey()
                );
            }
        }

        if (data.getTauntSource() != null
                && data.getTauntEntityUuid() != null) {

            LivingEntity taunter =
                    resolveActor(

                            level,

                            data.getTauntEntityUuid(),

                            data.getTauntSource()
                    );

            if (!isValidHateTarget(
                    enemy,
                    taunter
            )) {

                data.clearTaunt();
            }
        }
    }

    private static void updateTarget(

            ServerLevel level,

            Mob enemy,

            EnemyHateData data,

            long now
    ) {

        HateTargetAdapter adapter =
                findAdapter(enemy);

        if (adapter == null) {

            return;
        }

        LivingEntity current =
                enemy.getTarget();

        /*
         * 1. ホシノの強制挑発。
         *
         * 通常のヘイト比較より優先する。
         */
        if (data.hasTaunt(now)) {

            LivingEntity taunter =
                    resolveActor(

                            level,

                            data.getTauntEntityUuid(),

                            data.getTauntSource()
                    );

            if (isValidHateTarget(enemy, taunter)
                    && adapter.canTarget(enemy, taunter)) {

                if (current != taunter) {

                    switchTarget(

                            enemy,

                            taunter,

                            data,

                            adapter,

                            now,

                            "taunt"
                    );
                }

                return;
            }

            data.clearTaunt();
        }

        /*
         * 2. 通常ヘイト比較。
         */
        LivingEntity best = null;

        double bestHate = 0.0D;

        for (HateDebuff debuff :
                data.getDebuffsView().values()) {

            LivingEntity candidate =
                    resolveActor(

                            level,

                            debuff.getEntityUuid(),

                            debuff.getSource()
                    );

            if (!isValidHateTarget(
                    enemy,
                    candidate
            )) {

                continue;
            }

            if (!adapter.canTarget(
                    enemy,
                    candidate
            )) {

                continue;
            }

            double hate =
                    debuff.getLevel();

            /*
             * 同点の場合は現在の対象を維持。
             */
            if (hate > bestHate

                    || (
                    hate == bestHate
                            && candidate == current
            )) {

                best = candidate;

                bestHate = hate;
            }
        }

        if (best == null
                || best == current) {

            return;
        }

        /*
         * 現在有効な攻撃対象がいなければ、
         * ヘイトがある対象へ切り替える。
         */
        if (current == null
                || !current.isAlive()
                || current.level() != level) {

            switchTarget(

                    enemy,

                    best,

                    data,

                    adapter,

                    now,

                    "no_current_target"
            );

            return;
        }

        /*
         * 3. 頻繁なターゲット交代を防止。
         */
        if (now - data.getLastTargetSwitchTime()

                < TARGET_SWITCH_INTERVAL) {

            return;
        }

        if (bestHate < MIN_SWITCH_HATE) {

            return;
        }

        HateSource currentSource =
                HateSource.from(current);

        double currentHate =
                data.getHateLevel(currentSource);

        /*
         * 4. 十分なヘイト差が生じたら交代。
         */
        if (bestHate
                < currentHate + SWITCH_THRESHOLD) {

            return;
        }

        switchTarget(

                enemy,

                best,

                data,

                adapter,

                now,

                "higher_hate"
        );
    }

    private static void switchTarget(

            Mob enemy,

            LivingEntity target,

            EnemyHateData data,

            HateTargetAdapter adapter,

            long now,

            String reason
    ) {

        if (!adapter.changeTarget(
                enemy,
                target
        )) {

            return;
        }

        data.recordTargetSwitch(now);

        if (DEBUG_HATE) {

            StudentAiDebug.log(
                    StudentAiDebug.HATE_SWITCH,
                    "[HATE-SWITCH] "

                            + enemy.getName().getString()

                            + " -> "

                            + target.getName().getString()

                            + " reason="

                            + reason
            );
        }
    }

    @Nullable
    private static HateTargetAdapter findAdapter(
            Mob enemy
    ) {

        for (HateTargetAdapter adapter :
                ADAPTERS) {

            if (adapter.supports(enemy)) {

                return adapter;
            }
        }

        return null;
    }

    @Nullable
    private static LivingEntity resolveActor(

            ServerLevel level,

            @Nullable UUID entityUuid,

            @Nullable HateSource source
    ) {

        if (entityUuid == null
                || source == null) {

            return null;
        }

        Entity entity =
                level.getEntity(entityUuid);

        if (!(entity instanceof LivingEntity living)) {

            return null;
        }

        /*
         * 生徒ID・プレイヤーUUIDも照合する。
         */
        HateSource actual =
                HateSource.from(living);

        if (!source.equals(actual)) {

            return null;
        }

        return living;
    }

    private static boolean isValidActor(
            @Nullable LivingEntity actor
    ) {

        if (actor == null
                || !actor.isAlive()
                || actor.isRemoved()) {

            return false;
        }

        if (actor instanceof AbstractStudentEntity se) {

            return !se.isLifeLockedForGoal();
        }

        if (actor instanceof Player player) {

            return !player.isCreative()

                    && !player.isSpectator();
        }

        return false;
    }

    private static boolean isValidHateTarget(

            Mob enemy,

            @Nullable LivingEntity actor
    ) {

        if (!isValidActor(actor)) {

            return false;
        }

        if (actor.level() != enemy.level()) {

            return false;
        }

        return enemy.distanceToSqr(actor)

                <= MAX_HATE_DISTANCE
                * MAX_HATE_DISTANCE;
    }

    /*
     * 生徒AIから参照するためのAPI。
     */
    public static double getStudentHate(

            LivingEntity enemy,

            StudentId studentId
    ) {

        EnemyHateData data =
                getData(enemy);

        if (data == null) {

            return 0.0D;
        }

        return data.getHateLevel(

                HateSource.student(studentId)
        );
    }

    public static double getPlayerHate(

            LivingEntity enemy,

            UUID playerUuid
    ) {

        EnemyHateData data =
                getData(enemy);

        if (data == null) {

            return 0.0D;
        }

        return data.getHateLevel(

                HateSource.player(playerUuid)
        );
    }

    public static double getHate(

            LivingEntity enemy,

            LivingEntity actor
    ) {

        EnemyHateData data =
                getData(enemy);

        if (data == null) {

            return 0.0D;
        }

        return data.getHateLevel(

                HateSource.from(actor)
        );
    }

    public static boolean isActuallyTargeted(

            LivingEntity enemy,

            LivingEntity actor
    ) {

        return enemy instanceof Mob mob

                && mob.getTarget() == actor;
    }

    /*
     * サーバー終了時のデータ破棄。
     */
    public static void clearServer(
            MinecraftServer server
    ) {

        for (ServerLevel level :
                server.getAllLevels()) {

            WORLD_DATA.remove(level);
        }
    }
}