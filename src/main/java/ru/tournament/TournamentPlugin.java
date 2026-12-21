package ru.tournament;

import org.bukkit.plugin.java.JavaPlugin;

public class TournamentPlugin extends JavaPlugin {

    private TournamentManager manager;
    private ArenaManager arena;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        // Откладываем инициализацию на 1 тик, чтобы MultiWorld успел загрузить мир tur
        getServer().getScheduler().runTask(this, () -> {
            this.arena = new ArenaManager(getConfig());
            this.manager = new TournamentManager(this, arena);

            getCommand("tur").setExecutor(new TournamentCommand(this, manager));
            getServer().getPluginManager().registerEvents(new FightListener(manager), this);
            getServer().getPluginManager().registerEvents(new TournamentListener(manager), this);

            getLogger().info("TournamentPlugin включён.");
        });
    }

    @Override
    public void onDisable() {
        getLogger().info("TournamentPlugin выключен.");
    }
}
