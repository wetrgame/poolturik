package ru.tournament;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

public class TournamentListener implements Listener {

    private final TournamentManager manager;

    public TournamentListener(TournamentManager manager) {
        this.manager = manager;
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (!manager.isInTournament(p)) return;

        PlayerState st = manager.getState(p);
        if (st != PlayerState.FIGHTING) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!manager.isInTournament(p)) return;

        String msg = e.getMessage().toLowerCase();
        if (msg.equals("/tur") || msg.startsWith("/tur ")) return;
        if (p.hasPermission("tournament.admin")) return;

        e.setCancelled(true);
        p.sendMessage(manager.getMsg("commands-blocked"));
    }
}
