package ru.tournament;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class FightListener implements Listener {

    private final TournamentManager manager;

    public FightListener(TournamentManager manager) {
        this.manager = manager;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        if (!manager.isInTournament(victim)) return;
        if (manager.getState(victim) != PlayerState.FIGHTING) return;

        e.setDeathMessage(null);
        e.setKeepInventory(true);

        manager.handleFightEnd(victim.getUniqueId(), true);

        Bukkit.getScheduler().runTaskLater(
                Bukkit.getPluginManager().getPlugin("TournamentPlugin"),
                () -> {
                    victim.spigot().respawn();
                    victim.teleport(manager.getArena().getLoserRoom());
                    victim.getInventory().clear();
                    victim.getInventory().setHelmet(null);
                    victim.getInventory().setChestplate(null);
                    victim.getInventory().setLeggings(null);
                    victim.getInventory().setBoots(null);
                    victim.getInventory().setItemInOffHand(null);
                    victim.getInventory().setItemInMainHand(null);
                }, 1L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (!manager.isInTournament(p)) return;
        if (manager.getState(p) == PlayerState.FIGHTING) {
            manager.handleFightEnd(p.getUniqueId(), false);
        } else {
            manager.leave(p);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();

        // Если игрок вернулся и у него есть сохранённые данные (из файла) —
        // и он не в турнире, восстанавливаем
        if (!manager.isInTournament(p)) {
            manager.restorePlayerState(p);
        }

        // Боссбар набора, если идёт набор
        if (manager.getPhase() == Phase.RECRUITING && manager.getBossBarTask() != null) {
            manager.getBossBarTask().addPlayer(p);
        }
    }
}
