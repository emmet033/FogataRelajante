package com.servidor.fogatarelajante;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Lightable;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class FogataRelajante extends JavaPlugin implements CommandExecutor {

    private int radioBloques;
    private int tiempoRequerido;
    private int cooldownSegundos;
    private int duracionEfectos;
    private int nivelRegen;
    private int nivelLentitud;
    private String mensajeRelajacion;

    // Variables para el efecto de Cold Sweat
    private boolean modEfectoActivado;
    private String modEfectoId;
    private int modEfectoDuracion;
    private int modEfectoNivel;

    private final Map<UUID, Integer> segundosEnFogata = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        cargarConfiguracion();

        if (getCommand("fogatadar") != null) {
            getCommand("fogatadar").setExecutor(this);
        }
        if (getCommand("fogatareload") != null) {
            getCommand("fogatareload").setExecutor(this);
        }

        // Revisar cada 1 segundo (20 ticks)
        new BukkitRunnable() {
            @Override
            public void run() {
                long ahora = System.currentTimeMillis();

                for (Player jugador : Bukkit.getOnlinePlayers()) {
                    UUID uuid = jugador.getUniqueId();

                    if (cooldowns.containsKey(uuid)) {
                        long pasado = (ahora - cooldowns.get(uuid)) / 1000;
                        if (pasado < cooldownSegundos) {
                            segundosEnFogata.remove(uuid);
                            continue;
                        }
                    }

                    if (estaCercaDeFogataEncendida(jugador.getLocation(), radioBloques)) {
                        int acumulado = segundosEnFogata.getOrDefault(uuid, 0) + 1;

                        if (acumulado >= tiempoRequerido) {
                            aplicarBeneficio(jugador);
                            segundosEnFogata.remove(uuid);
                            cooldowns.put(uuid, ahora);
                        } else {
                            segundosEnFogata.put(uuid, acumulado);
                        }
                    } else {
                        segundosEnFogata.remove(uuid);
                    }
                }
            }
        }.runTaskTimer(this, 20L, 20L);

        getLogger().info("FogataRelajante activado correctamente.");
    }

    public void cargarConfiguracion() {
        reloadConfig();
        this.radioBloques = getConfig().getInt("radio-bloques", 4);
        this.tiempoRequerido = getConfig().getInt("tiempo-requerido-segundos", 600);
        this.cooldownSegundos = getConfig().getInt("cooldown-segundos", 1800);
        this.duracionEfectos = getConfig().getInt("duracion-efectos-segundos", 120);
        this.nivelRegen = getConfig().getInt("nivel-regeneracion", 0);
        this.nivelLentitud = getConfig().getInt("nivel-lentitud", 0);

        // Configuración del efecto de mod
        this.modEfectoActivado = getConfig().getBoolean("efecto-mod.activado", true);
        this.modEfectoId = getConfig().getString("efecto-mod.id-efecto", "cold_sweat:grace");
        this.modEfectoDuracion = getConfig().getInt("efecto-mod.duracion-segundos", 120);
        this.modEfectoNivel = getConfig().getInt("efecto-mod.nivel", 0);

        this.mensajeRelajacion = ChatColor.translateAlternateColorCodes('&',
                getConfig().getString("mensaje-relajacion", "&aEl ambiente de la fogata te relaja y cura tu cansancio."));
    }

    private boolean estaCercaDeFogataEncendida(Location loc, int radio) {
        if (loc.getWorld() == null) return false;
        int cx = loc.getBlockX();
        int cy = loc.getBlockY();
        int cz = loc.getBlockZ();

        for (int x = cx - radio; x <= cx + radio; x++) {
            for (int y = cy - 2; y <= cy + 2; y++) {
                for (int z = cz - radio; z <= cz + radio; z++) {
                    Block bloque = loc.getWorld().getBlockAt(x, y, z);
                    Material tipo = bloque.getType();
                    if (tipo == Material.CAMPFIRE || tipo == Material.SOUL_CAMPFIRE) {
                        if (bloque.getBlockData() instanceof Lightable) {
                            if (((Lightable) bloque.getBlockData()).isLit()) {
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    private void aplicarBeneficio(Player jugador) {
        int ticks = duracionEfectos * 20;
        jugador.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, ticks, nivelRegen));
        jugador.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, ticks, nivelLentitud));

        // Aplicar efecto del mod Cold Sweat en silencio (sin aviso en consola ni chat de admins)
        if (modEfectoActivado && modEfectoId != null && !modEfectoId.isEmpty()) {
            World mundo = jugador.getWorld();
            Boolean estadoOriginal = mundo.getGameRuleValue(GameRule.SEND_COMMAND_FEEDBACK);

            if (estadoOriginal != null && estadoOriginal) {
                mundo.setGameRule(GameRule.SEND_COMMAND_FEEDBACK, false);
            }

            String comando = "effect give " + jugador.getName() + " " + modEfectoId + " " + modEfectoDuracion + " " + modEfectoNivel + " true";
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), comando);

            if (estadoOriginal != null && estadoOriginal) {
                mundo.setGameRule(GameRule.SEND_COMMAND_FEEDBACK, true);
            }
        }

        jugador.sendMessage(mensajeRelajacion);
        jugador.playSound(jugador.getLocation(), Sound.BLOCK_CAMPFIRE_CRACKLE, 1.0f, 1.0f);
        jugador.getWorld().spawnParticle(Particle.HEART, jugador.getLocation().add(0, 1.5, 0), 5, 0.4, 0.4, 0.4);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();

        if (cmd.equals("fogatareload")) {
            cargarConfiguracion();
            sender.sendMessage(ChatColor.GREEN + "[FogataRelajante] Configuración recargada.");
            return true;
        }

        if (cmd.equals("fogatadar")) {
            if (args.length < 1) {
                sender.sendMessage(ChatColor.RED + "Uso: /fogatadar <jugador>");
                return true;
            }

            Player objetivo = Bukkit.getPlayer(args[0]);
            if (objetivo == null || !objetivo.isOnline()) {
                sender.sendMessage(ChatColor.RED + "El jugador " + args[0] + " no está en línea.");
                return true;
            }

            aplicarBeneficio(objetivo);
            sender.sendMessage(ChatColor.GREEN + "[FogataRelajante] Efecto aplicado inmediatamente a " + objetivo.getName() + ".");
            return true;
        }

        return false;
    }
}
