package dev.ander507.chalkline.mc;

import dev.ander507.chalkline.app.WorldId;
import java.net.InetSocketAddress;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** Names the world being played. */
final class Worlds {
    private Worlds() { }

    static WorldId current(Minecraft mc, Connection connection) {
        MinecraftServer local = mc.getSingleplayerServer();
        if (local != null) {
            // The host of a world opened to LAN stays on the integrated server, so it keeps its marks
            String folder = local.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
            return new WorldId(WorldId.Kind.SINGLEPLAYER, folder, local.getWorldData().getLevelName());
        }
        ServerData server = mc.getCurrentServer();
        if (server != null && server.isRealm()) {
            // The client never keeps the realm's numeric id, and its address changes; the name is what stays
            return new WorldId(WorldId.Kind.REALM, server.name, server.name);
        }
        if (server != null) {
            String key = address(server.ip);
            return new WorldId(WorldId.Kind.SERVER, key, server.name == null || server.name.isBlank() ? key : server.name);
        }
        String key = connection.getRemoteAddress() instanceof InetSocketAddress a
                ? host(a.getHostString()) + ":" + a.getPort() : "unknown";
        return new WorldId(WorldId.Kind.SERVER, key, key);
    }

    /** "Play.Example.net" becomes "play.example.net:25565". */
    static String address(String typed) {
        ServerAddress parsed = ServerAddress.parseString(typed);
        return host(parsed.getHost()) + ":" + parsed.getPort();
    }

    private static String host(String host) {
        String h = host.toLowerCase(Locale.ROOT);
        while (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        return h.indexOf(':') >= 0 && !h.startsWith("[") ? "[" + h + "]" : h;
    }
}
