package com.earth2me.essentials.spawn;

import com.earth2me.essentials.CommandSource;
import com.earth2me.essentials.commands.EssentialsCommand;
import org.bukkit.Server;

public class Commandspawnprotect extends EssentialsCommand {
    public Commandspawnprotect() {
        super("spawnprotect");
    }

    @Override
    public void run(final Server server, final CommandSource sender, final String commandLabel, final String[] args) throws Exception {
        if (args.length == 0) {
            sender.sendMessage(sender.tl("spawnprotectValue", server.getSpawnRadius()));
            return;
        }

        try {
            assert sender.getPlayer() != null;
            if (!sender.getPlayer().hasPermission("essentials.spawnprotect.set")) {
                throw new Exception(sender.tl("spawnprotectNoSetPermission"));
            }

            final int spawnProtection = Integer.parseInt(args[0]);
            if (spawnProtection < 0) {
                throw new Exception(sender.tl("spawnprotectBelowZero"));
            }

            server.setSpawnRadius(spawnProtection);
            sender.sendMessage(sender.tl("spawnprotectSuccess", spawnProtection));
        } catch (NumberFormatException e) {
            throw new Exception(sender.tl("spawnprotectInvalid"));
        }
    }
}
