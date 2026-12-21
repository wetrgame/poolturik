package ru.tournament;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;

public class ArenaManager {
    private final World world;
    private final Location fightPos1, fightPos2;
    private final Location waitingPlatform, winnerRoom, loserRoom, lobby;

    public ArenaManager(FileConfiguration cfg) {
        String worldName = cfg.getString("arena.world", "world");
        this.world = Bukkit.getWorld(worldName);
        if (world == null) {
            throw new IllegalStateException("Мир '" + worldName + "' не найден!");
        }
        this.fightPos1 = parse(cfg.getString("arena.fight-pos-1"));
        this.fightPos2 = parse(cfg.getString("arena.fight-pos-2"));
        this.waitingPlatform = parse(cfg.getString("arena.waiting-platform"));
        this.winnerRoom = parse(cfg.getString("arena.winner-room"));
        this.loserRoom = parse(cfg.getString("arena.loser-room"));
        this.lobby = parse(cfg.getString("arena.lobby"));
    }

    private Location parse(String s) {
        String[] p = s.split(";");
        double x = Double.parseDouble(p[0]);
        double y = Double.parseDouble(p[1]);
        double z = Double.parseDouble(p[2]);
        float yaw = Float.parseFloat(p[3]);
        float pitch = Float.parseFloat(p[4]);
        return new Location(world, x, y, z, yaw, pitch);
    }

    public Location getFightPos1() { return fightPos1.clone(); }
    public Location getFightPos2() { return fightPos2.clone(); }
    public Location getWaitingPlatform() { return waitingPlatform.clone(); }
    public Location getWinnerRoom() { return winnerRoom.clone(); }
    public Location getLoserRoom() { return loserRoom.clone(); }
    public Location getLobby() { return lobby.clone(); }
}
