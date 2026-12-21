package ru.tournament;

import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

public class BossBarTask extends BukkitRunnable {

    private final TournamentManager manager;
    private int secondsLeft;
    private final BossBar bar;

    public BossBarTask(TournamentPlugin plugin, TournamentManager manager, int secondsLeft) {
        this.manager = manager;
        this.secondsLeft = secondsLeft;
        this.bar = Bukkit.createBossBar(
                "Набор на турнир открыт! Для участия пиши /tur join [" + formatTime(secondsLeft) + "]",
                BarColor.GREEN, BarStyle.SOLID);
        for (Player p : Bukkit.getOnlinePlayers()) {
            bar.addPlayer(p);
        }
    }

    private static String formatTime(int sec) {
        return String.format("%02d:%02d", sec / 60, sec % 60);
    }

    public void addPlayer(Player p) {
        if (bar != null) bar.addPlayer(p);
    }

    /** Убирает боссбар с экранов всех игроков */
    public void removeAll() {
        if (bar != null) bar.removeAll();
    }

    @Override
    public void run() {
        if (secondsLeft <= 0 || manager.getPhase() != Phase.RECRUITING) {
            removeAll();
            cancel();
            if (manager.getPhase() == Phase.RECRUITING) {
                manager.onRecruitEnd();
            }
            return;
        }

        bar.setTitle("Набор на турнир открыт! Для участия пиши /tur join [" + formatTime(secondsLeft) + "]");
        bar.setProgress(Math.max(0, Math.min(1.0, secondsLeft / (double) manager.getRecruitSeconds())));
        secondsLeft--;
    }
}
