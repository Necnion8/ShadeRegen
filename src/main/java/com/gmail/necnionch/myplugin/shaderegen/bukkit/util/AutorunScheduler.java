package com.gmail.necnionch.myplugin.shaderegen.bukkit.util;

import com.gmail.necnionch.myplugin.shaderegen.bukkit.config.AutorunConfig;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;

public class AutorunScheduler {

    private final JavaPlugin plugin;
    private final AutorunConfig config;
    private final Runnable regeneration;

    private BukkitTask queueTask;
    private BukkitTask notifyTask;
    private BossBar bossBar;

    private ZonedDateTime nextExecution;
    private long previousRemaining = Long.MAX_VALUE;

    private final Set<Integer> notifiedTimings = new HashSet<>();

    public AutorunScheduler(JavaPlugin plugin, AutorunConfig config, Runnable regeneration) {
        this.plugin = plugin;
        this.config = config;
        this.regeneration = regeneration;
    }

    public void queue() {
        cancel();

        if (!config.isEnabled()) {
            plugin.getLogger().info("Autorun is disabled.");
            return;
        }

        nextExecution = calculateNextExecution(ZonedDateTime.now(config.getTimezone()));
        if (nextExecution == null) {
            plugin.getLogger().warning("Could not calculate next autorun execution.");
            return;
        }

        notifiedTimings.clear();
        previousRemaining = Long.MAX_VALUE;

        long delay = Math.max(1L, Duration.between(ZonedDateTime.now(config.getTimezone()), nextExecution).toMillis() / 50L);

        // 再生成を一度だけ予約
        queueTask = Bukkit.getScheduler().runTaskLater(plugin, this::execute, delay);

        // 通知が必要な場合だけ監視タスクを起動
        if (!config.alertTimings().isEmpty() && (config.isAlertMessage() || config.isAlertBossBar())) {
            notifyTask = Bukkit.getScheduler().runTaskTimer(plugin, this::notifyTick, 0L, 20L);
        }

        plugin.getLogger().info("Next autorun execution: " + nextExecution);
    }

    public void cancel() {
        if (queueTask != null) {
            queueTask.cancel();
            queueTask = null;
        }

        if (notifyTask != null) {
            notifyTask.cancel();
            notifyTask = null;
        }

        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }

        nextExecution = null;
        notifiedTimings.clear();
        previousRemaining = Long.MAX_VALUE;
    }

    private void notifyTick() {
        if (nextExecution == null) return;

        ZonedDateTime now = ZonedDateTime.now(config.getTimezone());
        long remaining = Duration.between(now, nextExecution).getSeconds();
        if (remaining <= 0) return;

        processAlerts(remaining, config);
        updateBossBar(remaining, config);

        previousRemaining = remaining;
    }

    private void execute() {
        queueTask = null;

        if (notifyTask != null) {
            notifyTask.cancel();
            notifyTask = null;
        }

        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }

        plugin.getLogger().info("Starting scheduled world regeneration.");

        try {
            regeneration.run();

        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Scheduled world regeneration failed.", e);
        }
    }

    /**
     * 通知処理。
     */
    private void processAlerts(long remaining, AutorunConfig settings) {
        for (int timing : settings.alertTimings()) {
            if (remaining > timing) continue;
            if (notifiedTimings.contains(timing)) continue;

            // タイマー開始時点で既に通知時刻を過ぎている場合は通知しない
            if (previousRemaining != Long.MAX_VALUE && previousRemaining <= timing) {
                notifiedTimings.add(timing);
                continue;
            }

            notifiedTimings.add(timing);

            if (settings.isAlertMessage()) {
                Bukkit.broadcastMessage(String.format(ChatColor.translateAlternateColorCodes('&', config.getAlertMessageText()), formatDuration(remaining)));
                plugin.getServer().getOnlinePlayers().forEach(p -> p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1f));
            }
        }
    }

    /**
     * BossBar 更新。
     */
    private void updateBossBar(long remaining, AutorunConfig settings) {
        if (!settings.isAlertBossBar()) return;

        long maximum = settings.alertTimings().stream()
                .mapToLong(Integer::longValue)
                .max()
                .orElse(0);

        // 最大通知時間に到達するまでは表示しない
        if (maximum <= 0 || remaining > maximum) return;

        // 初回到達時に生成
        if (bossBar == null) {
            bossBar = Bukkit.createBossBar("", BarColor.BLUE, BarStyle.SOLID);
        }

        double progress = Math.max(0.0, Math.min(1.0, (double) remaining / maximum));

        bossBar.setProgress(progress);
        bossBar.setTitle(String.format(ChatColor.translateAlternateColorCodes('&', config.getAlertBossBarTitle()), formatDuration(remaining)));

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!bossBar.getPlayers().contains(player)) {
                bossBar.addPlayer(player);
            }
        }
    }

    /**
     * 次回実行日時を計算。
     */
    private ZonedDateTime calculateNextExecution(ZonedDateTime now) {
        LocalTime time = config.getTime();
        if (time == null) return null;

        LocalDate date = now.toLocalDate();
        switch (config.getFrequency()) {
            case MONTHLY: {
                int day = config.getMonthly();

                for (int i = 0; i < 24; i++) {
                    LocalDate candidate = date.plusMonths(i).withDayOfMonth(1);
                    if (day > candidate.lengthOfMonth()) continue;

                    candidate = candidate.withDayOfMonth(day);
                    ZonedDateTime result = candidate
                            .atTime(time)
                            .atZone(config.getTimezone());

                    if (result.isAfter(now))
                        return result;
                }
                break;
            }
            case WEEKLY: {
                if (config.getWeekly() == null) return null;

                LocalDate candidate = date.with(TemporalAdjusters.nextOrSame(config.getWeekly()));
                ZonedDateTime result = candidate
                        .atTime(time)
                        .atZone(config.getTimezone());

                if (!result.isAfter(now)) {
                    candidate = candidate.plusWeeks(1);
                    result = candidate
                            .atTime(time)
                            .atZone(config.getTimezone());
                }
                return result;
            }
        }

        return null;
    }

    /**
     * 残り時間の表示。
     */
    private String formatDuration(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;

        if (hours > 0) {
            return String.format("%d時間%d分%d秒", hours, minutes, secs);
        }

        if (minutes > 0) {
            return String.format("%d分%d秒", minutes, secs);
        }

        return secs + "秒";
    }

    public ZonedDateTime getNextExecution() {
        return nextExecution;
    }

}