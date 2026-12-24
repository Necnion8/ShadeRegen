package com.gmail.necnionch.myplugin.shaderegen.bukkit.command;

import com.gmail.necnionch.myplugin.shaderegen.bukkit.ShadeRegen;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.ShadeRegenPlugin;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.SpawnSchematicGenerator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.ComponentBuilder;
import org.bukkit.entity.Player;

import java.time.ZonedDateTime;

public class MainCommand extends Command {

    private final ShadeRegen regen;

    public MainCommand(String name, ShadeRegen regen) {
        super(name, null);
        this.regen = regen;
        messagePrefix(Component.text()
                .append(Component.text("[", NamedTextColor.GRAY)
                .append(Component.text("ShadeRegen", NamedTextColor.GREEN))
                .append(Component.text("] ", NamedTextColor.GRAY))));
        addChild("regen", this::regen);
        addChild("build", this::build);
        addChild("reload", this::reload);
        addChildApply("autorun", c -> {
            c.addChild("info", this::infoAutoRun).defaultCommand();
            c.addChild("schedule", this::scheduleAutoRun);
            c.addChild("cancel", this::cancelAutoRun);
        });
        addChild("test", context -> {
            Player player = (Player) context.getSenderObject();
            ShadeRegenPlugin plugin = ShadeRegenPlugin.getPlugin(ShadeRegenPlugin.class);
            SpawnSchematicGenerator generator = plugin.getSpawnSchematicGenerator();
            boolean result;
            try {
                result = generator.generate(player.getWorld(), plugin.getWorldManager(), player.getLocation());
            } catch (Exception e) {
                e.printStackTrace();
                return;
            }
            context.send(Component.text("result: " + result));

        });
    }

    private void regen(Context context) {
        if (regen.isRunning()) {
            context.send(Component.text("既に再生成を実行しています", NamedTextColor.RED));
            return;
        }
        if (regen.isRunningRegen()) {
            context.send(Component.text("再生成を準備しているため実行できません", NamedTextColor.RED));
            return;
        }

        context.send(Component.text("再生成を開始します", NamedTextColor.GOLD));
        regen.regenerate().thenAccept(result -> {
            if (result) {
                context.send(Component.text("再生成が完了しました", NamedTextColor.GREEN));
            } else {
                context.send(Component.text("再生成に失敗しました", NamedTextColor.RED));
            }
        });
    }

    private void build(Context context) {
        if (regen.isRunningRegen()) {
            context.send(Component.text("既に事前生成を実行しています", NamedTextColor.RED));
            return;
        } if (regen.isRunning()) {
            context.send(Component.text("再生成実行中のため事前生成を開始できません", NamedTextColor.RED));
            return;
        }

        Player player = (context.getSenderObject() instanceof Player) ? (Player) context.getSenderObject() : null;

        context.send(Component.text("事前生成を開始します", NamedTextColor.GOLD));
        regen.startPregenAsync(status -> {
            switch (status) {
                case SUCCESS: {
                    context.send(Component.text("事前生成が完了しました", NamedTextColor.GREEN));
                    return;
                }
                case ERROR: {
                    context.send(Component.text("事前生成に失敗しました", NamedTextColor.RED));
                    return;
                }
            }
            if (player != null && player.isOnline()) {
                player.spigot().sendMessage(
                        ChatMessageType.ACTION_BAR,
                        new ComponentBuilder("事前生成中･･･ (" + status.name() + ")").color(ChatColor.GRAY).create());
            }
        });
    }

    private void reload(Context context) {
        regen.getScheduler().cancel();
        regen.getConfig().load();
        regen.getScheduler().queue();
        context.send(Component.text("再読み込みしました", NamedTextColor.GREEN));
    }

    private void infoAutoRun(Context context) {
        ZonedDateTime next = regen.getScheduler().getNextExecution();
        if (next == null) {
            context.send(Component.text("自動実行はスケジュールされていません"));
        } else {
            context.send(Component.text("自動実行スケジュール: " + next));
        }
    }

    private void scheduleAutoRun(Context context) {
        regen.getScheduler().queue();
        ZonedDateTime next = regen.getScheduler().getNextExecution();
        if (next == null) {
            context.send(Component.text("自動実行をスケジュールできませんでした", NamedTextColor.RED));
        } else {
            context.send(Component.text("自動実行をスケジュールしました: ", NamedTextColor.GREEN)
                    .append(Component.text(next.toString(), NamedTextColor.WHITE)));
        }
    }

    private void cancelAutoRun(Context context) {
        if (regen.getScheduler().getNextExecution() == null) {
            context.send(Component.text("自動実行はスケジュールされていません", NamedTextColor.RED));
        } else {
            context.send(Component.text("自動実行スケジュールを中止しました"));
        }
        regen.getScheduler().cancel();
    }

}
