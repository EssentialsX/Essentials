package com.earth2me.essentials.commands;

import com.earth2me.essentials.CommandSource;
import com.earth2me.essentials.utils.NumberUtil;
import org.bukkit.Server;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class Commandjailedplayers extends EssentialsCommand {
    private static final int PLAYERS_PER_PAGE = 10;

    public Commandjailedplayers() {
        super("jailedplayers");
    }

    @Override
    protected void run(final Server server, final CommandSource sender, final String commandLabel, final String[] args) throws Exception {
        if (ess.getJailedPlayers() == null || ess.getJailedPlayers().isEmpty()) {
            sender.sendTl("jailedPlayersEmpty");
            return;
        }

        final List<Player> jailedPlayers = new ArrayList<>(ess.getJailedPlayers());
        jailedPlayers.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));

        final int maxPages = (int) Math.ceil(jailedPlayers.size() / (double) PLAYERS_PER_PAGE);
        int page = 1;
        if (args.length > 0 && NumberUtil.isInt(args[0])) {
            page = Math.max(1, Math.min(Integer.parseInt(args[0]), maxPages));
        }

        if (maxPages > 1) {
            sender.sendTl("jailedPlayersCount", jailedPlayers.size(), page, maxPages);
        } else {
            sender.sendTl("jailedPlayersTitle");
        }

        final int start = (page - 1) * PLAYERS_PER_PAGE;
        for (final Player player : jailedPlayers.subList(start, Math.min(start + PLAYERS_PER_PAGE, jailedPlayers.size()))) {
            sender.sendTl("jailedPlayersEntry", player.getName(), ess.getUser(player).getJail());
        }
    }
}
