package ru.tournament;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.*;

public class TournamentManager {

    private final TournamentPlugin plugin;
    private final ArenaManager arena;
    private final SavedStateStorage storage;

    private Phase phase = Phase.IDLE;
    private final Map<UUID, PlayerState> states = new HashMap<>();
    private final Map<UUID, Location> entryLocations = new HashMap<>();
    private final List<UUID> queue = new ArrayList<>();
    private final List<UUID> spectators = new ArrayList<>();
    private final Set<UUID> allParticipants = new HashSet<>();
    private UUID current1, current2;
    private int recruitSeconds;
    private BossBarTask bossBarTask;

    public TournamentManager(TournamentPlugin plugin, ArenaManager arena) {
        this.plugin = plugin;
        this.arena = arena;
        this.storage = new SavedStateStorage(plugin);
        this.recruitSeconds = plugin.getConfig().getInt("recruit-time-seconds", 600);
    }

    public Phase getPhase() { return phase; }
    public boolean isInTournament(Player p) { return states.containsKey(p.getUniqueId()); }
    public PlayerState getState(Player p) { return states.get(p.getUniqueId()); }
    public ArenaManager getArena() { return arena; }
    public int getRecruitSeconds() { return recruitSeconds; }
    public BossBarTask getBossBarTask() { return bossBarTask; }

    private String msg(String key) {
        return ChatColor.translateAlternateColorCodes('&',
                plugin.getConfig().getString("messages.prefix", "") +
                plugin.getConfig().getString("messages." + key, key));
    }

    private String msg(String key, String... repl) {
        String s = msg(key);
        for (int i = 0; i < repl.length; i += 2) {
            s = s.replace(repl[i], repl[i + 1]);
        }
        return s;
    }

    public String getMsg(String key) {
        return msg(key);
    }

    private boolean checkCanEnter(Player p) {
        if (p.isFlying() || p.getAllowFlight()) {
            p.sendMessage(msg("cannot-join-fly"));
            return false;
        }
        if (p.hasMetadata("god") && !p.getMetadata("god").isEmpty()) {
            p.sendMessage(msg("cannot-join-god"));
            return false;
        }
        if (p.getGameMode() != GameMode.SURVIVAL) {
            p.sendMessage(msg("cannot-join-gm"));
            return false;
        }
        return true;
    }

    private void savePlayerState(Player p) {
        UUID id = p.getUniqueId();
        storage.save(id, p.getInventory().getContents().clone(),
                new ArrayList<>(p.getActivePotionEffects()));
    }

    public void restorePlayerState(Player p) {
        UUID id = p.getUniqueId();
        SavedStateStorage.SavedData data = storage.load(id);
        if (data == null) return;

        clearInventory(p);
        for (PotionEffect eff : new ArrayList<>(p.getActivePotionEffects())) {
            p.removePotionEffect(eff.getType());
        }
        p.getInventory().setContents(data.contents);
        for (PotionEffect eff : data.effects) {
            p.addPotionEffect(eff);
        }
        storage.delete(id);
    }

    public void start(Player admin) {
        if (phase != Phase.IDLE) {
            admin.sendMessage(msg("tournament-already-running"));
            return;
        }
        if (bossBarTask != null) {
            bossBarTask.removeAll();
            bossBarTask.cancel();
            bossBarTask = null;
        }

        phase = Phase.RECRUITING;
        states.clear();
        entryLocations.clear();
        queue.clear();
        spectators.clear();
        allParticipants.clear();

        Bukkit.broadcastMessage(msg("recruit-started"));
        bossBarTask = new BossBarTask(plugin, this, recruitSeconds);
        bossBarTask.runTaskTimer(plugin, 0L, 20L);
    }

    public void stop(Player admin) {
        if (phase == Phase.IDLE) {
            admin.sendMessage(msg("tournament-not-recruiting"));
            return;
        }
        if (bossBarTask != null) {
            bossBarTask.removeAll();
            bossBarTask.cancel();
            bossBarTask = null;
        }
        phase = Phase.IDLE;
        Bukkit.broadcastMessage(msg("tournament-stopped"));
        resetAll();
    }

    public void now(Player admin) {
        if (phase != Phase.RECRUITING) {
            admin.sendMessage(msg("tournament-not-recruiting"));
            return;
        }
        if (bossBarTask != null) {
            bossBarTask.removeAll();
            bossBarTask.cancel();
            bossBarTask = null;
        }
        Bukkit.broadcastMessage(msg("tournament-now"));
        onRecruitEnd();
    }

    public void join(Player p) {
        if (phase != Phase.RECRUITING) {
            p.sendMessage(msg("tournament-not-recruiting"));
            return;
        }
        if (isInTournament(p)) {
            p.sendMessage(msg("already-in-tournament"));
            return;
        }
        if (!checkCanEnter(p)) return;

        UUID id = p.getUniqueId();
        entryLocations.put(id, p.getLocation().clone());
        savePlayerState(p);

        states.put(id, PlayerState.QUEUED);
        queue.add(id);
        allParticipants.add(id);

        p.teleport(arena.getWaitingPlatform());
        p.setGameMode(GameMode.SURVIVAL);
        clearInventory(p);
        for (PotionEffect eff : new ArrayList<>(p.getActivePotionEffects())) {
            p.removePotionEffect(eff.getType());
        }
        p.sendMessage(msg("joined-tournament"));
    }

    public void spec(Player p) {
        if (phase == Phase.IDLE || phase == Phase.FINISHED) {
            p.sendMessage(msg("tournament-not-recruiting"));
            return;
        }
        if (isInTournament(p)) {
            p.sendMessage(msg("already-in-tournament"));
            return;
        }
        if (!checkCanEnter(p)) return;

        UUID id = p.getUniqueId();
        entryLocations.put(id, p.getLocation().clone());
        savePlayerState(p);

        states.put(id, PlayerState.SPECTATOR);
        spectators.add(id);
        allParticipants.add(id);

        p.teleport(arena.getWaitingPlatform());
        p.setGameMode(GameMode.SURVIVAL);
        clearInventory(p);
        for (PotionEffect eff : new ArrayList<>(p.getActivePotionEffects())) {
            p.removePotionEffect(eff.getType());
        }
        p.sendMessage(msg("joined-spectator"));
    }

    public void leave(Player p) {
        if (!isInTournament(p)) return;
        PlayerState st = getState(p);
        if (st == PlayerState.FIGHTING) {
            handleFightEnd(p.getUniqueId(), false);
        }
        UUID id = p.getUniqueId();
        states.remove(id);
        queue.remove(id);
        spectators.remove(id);
        allParticipants.remove(id);

        teleportBack(p, id);
        p.setGameMode(GameMode.SURVIVAL);
        restorePlayerState(p);
        p.sendMessage(msg("left-tournament"));
    }

    public void onRecruitEnd() {
        if (phase != Phase.RECRUITING) return;
        if (queue.size() < 2) {
            Bukkit.broadcastMessage(msg("not-enough-players"));
            resetAll();
            phase = Phase.IDLE;
            return;
        }
        phase = Phase.FIGHTING;
        Bukkit.broadcastMessage(msg("recruit-ended"));
        startNextFight();
    }

    private void startNextFight() {
        queue.removeIf(id -> states.get(id) == PlayerState.LOSER);

        if (queue.size() < 2) {
            finishTournament();
            return;
        }

        current1 = queue.remove(0);
        current2 = queue.remove(0);
        states.put(current1, PlayerState.FIGHTING);
        states.put(current2, PlayerState.FIGHTING);

        Player p1 = Bukkit.getPlayer(current1);
        Player p2 = Bukkit.getPlayer(current2);

        if (p1 == null && p2 != null) { handleFightEnd(current2, true); return; }
        if (p2 == null && p1 != null) { handleFightEnd(current1, true); return; }
        if (p1 == null && p2 == null) { startNextFight(); return; }

        p1.teleport(arena.getFightPos1());
        p2.teleport(arena.getFightPos2());
        giveKit(p1);
        giveKit(p2);
        p1.setGameMode(GameMode.SURVIVAL);
        p2.setGameMode(GameMode.SURVIVAL);
        p1.setAllowFlight(false);
        p2.setAllowFlight(false);

        Bukkit.broadcastMessage(msg("fight-started",
                "%p1%", p1.getName(), "%p2%", p2.getName()));
    }

    public void handleFightEnd(UUID loserId, boolean winnerIsOther) {
        UUID winnerId = loserId.equals(current1) ? current2 : current1;
        Player loser = Bukkit.getPlayer(loserId);
        Player winner = Bukkit.getPlayer(winnerId);

        if (loser != null) {
            states.put(loserId, PlayerState.LOSER);
            clearInventory(loser);
            loser.teleport(arena.getLoserRoom());
            loser.setGameMode(GameMode.SURVIVAL);
        }
        if (winner != null) {
            states.put(winnerId, PlayerState.WINNER);
            clearInventory(winner);
            winner.teleport(arena.getWinnerRoom());
            winner.setGameMode(GameMode.SURVIVAL);
            Bukkit.broadcastMessage(msg("duel-winner", "%player%", winner.getName()));
            queue.add(winnerId);
        }

        current1 = null;
        current2 = null;

        Bukkit.getScheduler().runTaskLater(plugin, this::startNextFight, 40L);
    }

    private void finishTournament() {
        phase = Phase.FINISHED;
        Bukkit.broadcastMessage(msg("tournament-cancelled"));

        for (UUID id : new ArrayList<>(allParticipants)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                teleportBack(p, id);
                p.setGameMode(GameMode.SURVIVAL);
                restorePlayerState(p);
            } else {
                // Игрок оффлайн — его данные уже в файле, он восстановится при входе
            }
        }
        states.clear();
        entryLocations.clear();
        queue.clear();
        spectators.clear();
        allParticipants.clear();
        phase = Phase.IDLE;
    }

    private void resetAll() {
        for (UUID id : new ArrayList<>(allParticipants)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                teleportBack(p, id);
                p.setGameMode(GameMode.SURVIVAL);
                restorePlayerState(p);
            }
        }
        states.clear();
        entryLocations.clear();
        queue.clear();
        spectators.clear();
        allParticipants.clear();
    }

    private void teleportBack(Player p, UUID id) {
        Location loc = entryLocations.get(id);
        if (loc != null) {
            p.teleport(loc);
        } else {
            p.teleport(arena.getLobby());
        }
    }

    private void clearInventory(Player p) {
        p.getInventory().clear();
        p.getInventory().setHelmet(null);
        p.getInventory().setChestplate(null);
        p.getInventory().setLeggings(null);
        p.getInventory().setBoots(null);
        p.getInventory().setItemInOffHand(null);
        p.getInventory().setItemInMainHand(null);
    }

    private void giveKit(Player p) {
        p.getInventory().clear();
        p.getInventory().setHelmet(new ItemStack(Material.NETHERITE_HELMET));
        p.getInventory().setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
        p.getInventory().setLeggings(new ItemStack(Material.NETHERITE_LEGGINGS));
        p.getInventory().setBoots(new ItemStack(Material.NETHERITE_BOOTS));
        p.getInventory().setItemInMainHand(new ItemStack(Material.NETHERITE_SWORD));
        p.getInventory().addItem(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 1));
        p.getInventory().addItem(new ItemStack(Material.GOLDEN_APPLE, 1));
        for (PotionEffect eff : p.getActivePotionEffects()) {
            p.removePotionEffect(eff.getType());
        }
    }
}
