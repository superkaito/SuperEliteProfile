package net.superelite.profile.utils;

import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import net.superelite.profile.state.SessionState;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DiagnosticLogger {

    private final SuperEliteProfile plugin;
    private final Logger logger;

    public DiagnosticLogger(SuperEliteProfile plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }

    public void info(String message) {
        logger.info("[SuperEliteProfile] " + message);
    }

    public void warn(String message) {
        logger.warning("[SuperEliteProfile] " + message);
    }

    public void error(String message, Throwable throwable) {
        logger.log(Level.SEVERE, "[SuperEliteProfile] " + message, throwable);
    }

    public void debug(String message) {
        if (plugin.getPluginConfig().isDebug()) {
            logger.info("[SuperEliteProfile][DEBUG] " + message);
        }
    }

    public void playerConnected(UUID playerId) {
        info("Jugador conectado: " + playerId);
        info("Esperando autenticacion");
    }

    public void authenticationCompleted(Player player, String method) {
        info("Autenticacion completada mediante nLogin (" + method + ") para " + player.getName());
    }

    public void stateChange(Player player, SessionState from, SessionState to) {
        debug("Estado " + player.getName() + ": " + from + " -> " + to);
    }

    public void preparingSelection(Player player) {
        info("Preparando seleccion de perfil para " + player.getName());
    }

    public void movedToSelection(Player player) {
        info("Jugador trasladado a ubicacion de seleccion: " + player.getName());
    }

    public void waitingMenu(Player player) {
        info("Esperando apertura automatica de MMOProfiles: " + player.getName());
    }

    public void menuDetected(Player player) {
        info("Menu de seleccion detectado: " + player.getName());
    }

    public void menuMissing(Player player) {
        warn("Menu de MMOProfiles no detectado dentro del tiempo configurado: " + player.getName());
    }

    public void profileSelectionReceived(Player player, String profileName) {
        info("Seleccion de perfil recibida: " + player.getName() + " -> " + profileName);
    }

    public void waitingProfileLoad(Player player) {
        info("Esperando finalizacion de carga: " + player.getName());
    }

    public void profileReady(Player player, String profileName) {
        info("Perfil completamente preparado: " + player.getName() + " (" + profileName + ")");
    }

    public void serverEntry(Player player) {
        info("Iniciando proceso de entrada: " + player.getName());
    }

    public void teleportLobby(Player player) {
        info("Teletransportando al lobby: " + player.getName());
    }

    public void teleportCompleted(Player player) {
        info("Teletransporte completado: " + player.getName());
    }

    public void unlocked(Player player) {
        info("Jugador desbloqueado: " + player.getName());
    }

    public void completed(Player player) {
        info("Entrada finalizada correctamente: " + player.getName());
    }

    public void logServiceStatus(boolean nlogin, boolean mmoprofiles) {
        info("Servicio nLogin disponible: " + nlogin);
        info("Servicio MMOProfiles disponible: " + mmoprofiles);
    }

    public void dumpSession(Player player, PlayerSession session) {
        info("Diagnostico " + player.getName()
                + " estado=" + session.getState()
                + " menu=" + session.isMenuDetected()
                + " perfil=" + session.getSelectedProfileName()
                + " error=" + session.getLastError());
        for (String entry : session.getDebugTrail()) {
            debug("Trail " + player.getName() + ": " + entry);
        }
    }
}