package net.superelite.profile.integration.mmoprofiles;

import fr.phoenixdevt.profiles.PlayerProfile;
import fr.phoenixdevt.profiles.ProfileList;
import fr.phoenixdevt.profiles.ProfileProvider;
import net.superelite.profile.SuperEliteProfile;
import net.superelite.profile.models.PlayerSession;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class MMOProfilesProfileResolver {

    private final SuperEliteProfile plugin;

    public MMOProfilesProfileResolver(SuperEliteProfile plugin) {
        this.plugin = plugin;
    }

    public Optional<ProfileList> resolvePlayerData(Player player, PlayerSession session) {
        plugin.getMmoProfilesIntegration().refreshProvider();
        ProfileProvider provider = plugin.getMmoProfilesIntegration().getProvider();
        if (provider == null) {
            return Optional.empty();
        }
        for (UUID candidate : buildUuidCandidates(player, session)) {
            try {
                ProfileList data = provider.getPlayerData(candidate);
                if (data != null) {
                    session.setProfileListUuid(data.getUniqueId());
                    return Optional.of(data);
                }
            } catch (Throwable throwable) {
                plugin.getDiagnosticLogger().debug("getPlayerData(" + candidate + ") fallo: " + throwable.getMessage());
            }
        }
        return Optional.empty();
    }

    public Optional<PlayerProfile> resolveActiveProfile(Player player, PlayerSession session, ProfileList data) {
        if (data == null) {
            return Optional.empty();
        }
        PlayerProfile current = safeCurrent(data);
        if (current != null) {
            return Optional.of(current);
        }
        UUID selectedId = session.getSelectedProfileId();
        if (selectedId != null) {
            PlayerProfile byId = safeProfile(data, selectedId);
            if (byId != null) {
                return Optional.of(byId);
            }
        }
        PlayerProfile reflected = reflectCurrentProfile(data);
        if (reflected != null) {
            return Optional.of(reflected);
        }
        return Optional.empty();
    }

    public boolean isProfileReady(Player player, PlayerSession session, ProfileList data, PlayerProfile profile) {
        if (session.isProfileApplyNotified()) {
            return true;
        }
        PlayerProfile current = data != null ? safeCurrent(data) : null;
        if (current != null) {
            return true;
        }
        if (profile == null) {
            return isSelectionGraceReady(session);
        }
        UUID selectedId = session.getSelectedProfileId();
        if (selectedId != null && selectedId.equals(profile.getUniqueId())) {
            return isSelectionGraceReady(session);
        }
        return false;
    }

    private boolean isSelectionGraceReady(PlayerSession session) {
        if (session.getSelectedProfileName() == null || session.getWaitingProfileLoadSince() <= 0L) {
            return false;
        }
        long waited = System.currentTimeMillis() - session.getWaitingProfileLoadSince();
        return !session.isProfileMenuOpen() && waited >= 800L;
    }

    private List<UUID> buildUuidCandidates(Player player, PlayerSession session) {
        Set<UUID> uuids = new LinkedHashSet<>();
        if (session.getProfileListUuid() != null) {
            uuids.add(session.getProfileListUuid());
        }
        uuids.add(player.getUniqueId());
        OfflinePlayer offline = Bukkit.getOfflinePlayer(player.getName());
        if (offline != null) {
            uuids.add(offline.getUniqueId());
        }
        String realName = plugin.getNLoginIntegration().getRealName(player.getName());
        if (realName != null) {
            uuids.add(Bukkit.getOfflinePlayer(realName).getUniqueId());
            Player online = Bukkit.getPlayerExact(realName);
            if (online != null) {
                uuids.add(online.getUniqueId());
            }
        }
        return new ArrayList<>(uuids);
    }

    private static PlayerProfile safeCurrent(ProfileList data) {
        try {
            return data.getCurrent();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static PlayerProfile safeProfile(ProfileList data, UUID id) {
        try {
            return data.getProfile(id);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private PlayerProfile reflectCurrentProfile(ProfileList data) {
        try {
            for (java.lang.reflect.Method method : data.getClass().getMethods()) {
                String name = method.getName().toLowerCase();
                if (!name.contains("current") && !name.contains("selected") && !name.contains("active")) {
                    continue;
                }
                if (method.getParameterCount() != 0) {
                    continue;
                }
                if (!PlayerProfile.class.isAssignableFrom(method.getReturnType())) {
                    continue;
                }
                Object value = method.invoke(data);
                if (value instanceof PlayerProfile profile) {
                    plugin.getDiagnosticLogger().debug("Perfil obtenido por reflexion: " + method.getName());
                    return profile;
                }
            }
        } catch (Throwable throwable) {
            plugin.getDiagnosticLogger().debug("Reflexion ProfileList fallo: " + throwable.getMessage());
        }
        return null;
    }
}