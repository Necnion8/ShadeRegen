package com.gmail.necnionch.myplugin.shaderegen.bukkit.config;

import org.bukkit.configuration.ConfigurationSection;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class AutorunConfig {

    private final Supplier<ConfigurationSection> config;
    private boolean invalidSetting;
    private ZoneId timezone;
    private Frequency frequency;
    private int monthly;
    private DayOfWeek weekly;
    private LocalTime time;
    private final List<Integer> alertTimings = new ArrayList<>();

    public AutorunConfig(Supplier<ConfigurationSection> config) {
        this.config = config;
    }

    public void onLoaded(Logger log) {
        invalidSetting = false;

        String tmp = config.get().getString("timezone", "local");
        timezone = ZoneId.systemDefault();
        if (tmp != null && !tmp.equalsIgnoreCase("local")) {
            try {
                timezone = ZoneId.of(tmp);
            } catch (Exception e) {
                log.warning("Invalid autorun.timezone specified: " + tmp);
                invalidSetting = true;
            }
        }

        tmp = Optional.ofNullable(config.get().getString("timing.frequency")).orElse("monthly");
        try {
            frequency = Frequency.valueOf(tmp.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            log.warning("Invalid autorun.timing.frequency specified: " + tmp);
            invalidSetting = true;
        }

        if (Frequency.MONTHLY == frequency) {
            monthly = config.get().getInt("timing.monthly", 1);
            if (monthly < 1 || monthly > 31) {
                log.warning("Invalid autorun.timing.monthly specified: " + monthly);
                invalidSetting = true;
            }

        } else if (Frequency.WEEKLY == frequency) {
            tmp = Optional.ofNullable(config.get().getString("timing.weekly")).orElse("");
            try {
                weekly = DayOfWeek.valueOf(tmp.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                log.warning("Invalid autorun.timing.weekly specified: " + tmp);
                invalidSetting = true;
            }
        }

        tmp = Optional.ofNullable(config.get().getString("timing.time")).orElse("00:00");
        try {
            time = LocalTime.parse(tmp);
        } catch (DateTimeParseException e) {
            log.warning("Invalid autorun.timing.time: " + tmp);
            invalidSetting = true;
        }

        if (invalidSetting && config.get().getBoolean("enabled")) {
            log.severe("Autorun is disabled");
        }

        alertTimings.clear();
        alertTimings.addAll(loadListTimings(log, config.get().getStringList("alert.timings")));
    }

    public boolean isEnabled() {
        return !invalidSetting && config.get().getBoolean("enabled");
    }

    public ZoneId getTimezone() {
        return timezone;
    }

    public Frequency getFrequency() {
        return frequency;
    }

    public int getMonthly() {
        return monthly;
    }

    public DayOfWeek getWeekly() {
        return weekly;
    }

    public LocalTime getTime() {
        return time;
    }

    public boolean isAlertMessage() {
        return config.get().getBoolean("alert.message-enabled", true);
    }

    public boolean isAlertBossBar() {
        return config.get().getBoolean("alert.bossbar-enabled", true);
    }

    public List<Integer> alertTimings() {
        return alertTimings;
    }

    public String getAlertMessageText() {
        return config.get().getString("alert.message", "&eワールド再生成まで残り &6%s &eです");
    }

    public String getAlertBossBarTitle() {
        return config.get().getString("alert.bossbar", "&bワールド再生成まで %s");
    }


    private List<Integer> loadListTimings(Logger log, List<String> texts) {
        Pattern pattern = Pattern.compile("^(\\d+)([hms])$", Pattern.CASE_INSENSITIVE);
        List<Integer> values = new ArrayList<>();

        for (String text : texts) {
            if (text == null) continue;
            text = text.trim();

            try {
                values.add(Integer.parseInt(text));
                continue;
            } catch (NumberFormatException ignored) {
            }

            Matcher matcher = pattern.matcher(text);
            if (!matcher.matches()) {
                log.warning("Invalid time format: " + text);
                continue;
            }

            try {
                int amount = Integer.parseInt(matcher.group(1));
                int multiplier;
                switch (matcher.group(2).toLowerCase(Locale.ROOT)) {
                    case "h": {
                        multiplier = 3600;
                        break;
                    }
                    case "m": {
                        multiplier = 60;
                        break;
                    }
                    case "s": {
                        multiplier = 1;
                        break;
                    }
                    default: {
                        throw new IllegalArgumentException();
                    }
                }
                values.add(Math.multiplyExact(amount, multiplier));

            } catch (ArithmeticException | IllegalArgumentException e) {
                log.warning("Invalid time format: " + text);
            }
        }

        values.removeIf(value -> value < 0);
        if (values.isEmpty()) {
            IntStream.rangeClosed(1, 10).forEach(values::add);
            values.add(10 * 60);
        }

        return values.stream()
                .distinct()
                .sorted(Comparator.reverseOrder())
                .collect(Collectors.toList());
    }

    public enum Frequency {
        MONTHLY,
        WEEKLY
    }

}
