package ru.tournament;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeWrapper;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class SavedStateStorage {

    private final TournamentPlugin plugin;
    private final File folder;

    public SavedStateStorage(TournamentPlugin plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "saved");
        if (!folder.exists()) folder.mkdirs();
    }

    private File fileFor(UUID id) {
        return new File(folder, id.toString() + ".yml");
    }

    public void save(UUID id, ItemStack[] contents, Collection<PotionEffect> effects) {
        File file = fileFor(id);
        YamlConfiguration cfg = new YamlConfiguration();

        // Сериализуем предметы как список
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack item : contents) {
            items.add(item);
        }
        cfg.set("inventory", items);

        // Сериализуем эффекты вручную
        List<Map<String, Object>> effList = new ArrayList<>();
        for (PotionEffect eff : effects) {
            Map<String, Object> map = new HashMap<>();
            map.put("type", eff.getType().getName());
            map.put("duration", eff.getDuration());
            map.put("amplifier", eff.getAmplifier());
            map.put("ambient", eff.isAmbient());
            map.put("particles", eff.hasParticles());
            map.put("icon", eff.hasIcon());
            effList.add(map);
        }
        cfg.set("effects", effList);

        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось сохранить состояние игрока " + id + ": " + e.getMessage());
        }
    }

    public boolean has(UUID id) {
        return fileFor(id).exists();
    }

    public SavedData load(UUID id) {
        File file = fileFor(id);
        if (!file.exists()) return null;

        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        List<ItemStack> items = (List<ItemStack>) cfg.getList("inventory");
        ItemStack[] contents = new ItemStack[41];
        if (items != null) {
            for (int i = 0; i < Math.min(items.size(), 41); i++) {
                contents[i] = items.get(i);
            }
        }

        List<PotionEffect> effects = new ArrayList<>();
        List<Map<?, ?>> effList = cfg.getMapList("effects");
        for (Map<?, ?> map : effList) {
            try {
                String typeName = String.valueOf(map.get("type"));
                PotionEffectType type = PotionEffectType.getByName(typeName);
                if (type == null) continue;
                int duration = ((Number) map.get("duration")).intValue();
                int amplifier = ((Number) map.get("amplifier")).intValue();
                boolean ambient = Boolean.TRUE.equals(map.get("ambient"));
                boolean particles = Boolean.TRUE.equals(map.get("particles"));
                boolean icon = Boolean.TRUE.equals(map.get("icon"));
                effects.add(new PotionEffect(type, duration, amplifier, ambient, particles, icon));
            } catch (Exception ignored) {}
        }

        return new SavedData(contents, effects);
    }

    public void delete(UUID id) {
        File file = fileFor(id);
        if (file.exists()) file.delete();
    }

    public static class SavedData {
        public final ItemStack[] contents;
        public final List<PotionEffect> effects;

        public SavedData(ItemStack[] contents, List<PotionEffect> effects) {
            this.contents = contents;
            this.effects = effects;
        }
    }
}
