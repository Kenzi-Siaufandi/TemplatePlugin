package com.github.kenzisiaufandi.example.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import revxrsal.commands.bukkit.BukkitLamp;
import revxrsal.commands.bukkit.BukkitLampConfig;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

class AdminCommandTest {
    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        var plugin = MockBukkit.createMockPlugin();
        var config = BukkitLampConfig.<BukkitCommandActor>builder(plugin).disableBrigadier().build();
        BukkitLamp.builder(config).build().register(new AdminCommand());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void adminCanReadHelpWithDefaultPage() {
        var player = server.addPlayer();
        player.setOp(true);

        assertTrue(server.dispatchCommand(player, "example help"));
        assertEquals("No commands are available.", player.nextMessage());
    }

    @Test
    void playerWithoutPermissionCannotReadAdminHelp() {
        var player = server.addPlayer();
        player.setOp(false);
        assertFalse(player.hasPermission("example.admin"));

        server.dispatchCommand(player, "example help");

        String message = player.nextMessage();
        assertNotNull(message);
        assertTrue(message.contains("You do not have permission"));
    }

    @Test
    void adminCanRequestAnExplicitHelpPage() {
        var player = server.addPlayer();
        player.setOp(true);

        assertTrue(server.dispatchCommand(player, "example help 1"));
        assertEquals("No commands are available.", player.nextMessage());
    }
}
