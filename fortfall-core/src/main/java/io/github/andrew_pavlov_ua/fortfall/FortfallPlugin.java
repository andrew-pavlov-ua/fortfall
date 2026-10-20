package io.github.andrew_pavlov_ua.fortfall;

import fr.xephi.authme.api.v3.AuthMeApi;
import io.github.andrew_pavlov_ua.fortfall.anticheat.XrayWatch;
import io.github.andrew_pavlov_ua.fortfall.commands.CommandRegistry;
import io.github.andrew_pavlov_ua.fortfall.events.Starfall;
import io.github.andrew_pavlov_ua.fortfall.friends.Friends;
import io.github.andrew_pavlov_ua.fortfall.heart.FortressHearts;
import io.github.andrew_pavlov_ua.fortfall.titles.Titles;
import io.github.andrew_pavlov_ua.fortfall.items.Items;
import io.github.andrew_pavlov_ua.fortfall.items.Recipes;
import io.github.andrew_pavlov_ua.fortfall.listeners.ClaimCommands;
import io.github.andrew_pavlov_ua.fortfall.listeners.HomeCommands;
import io.github.andrew_pavlov_ua.fortfall.listeners.OwnCommands;
import io.github.andrew_pavlov_ua.fortfall.listeners.ItemListener;
import io.github.andrew_pavlov_ua.fortfall.listeners.RtpCooldown;
import io.github.andrew_pavlov_ua.fortfall.listeners.StarTools;
import io.github.andrew_pavlov_ua.fortfall.menus.Menu;
import io.github.andrew_pavlov_ua.fortfall.raid.RaidListener;
import io.github.andrew_pavlov_ua.fortfall.raid.SpawnerRaids;
import io.github.andrew_pavlov_ua.fortfall.spawn.Citadel;
import io.github.andrew_pavlov_ua.fortfall.crown.Crown;
import io.github.andrew_pavlov_ua.fortfall.season.Seasons;
import io.github.andrew_pavlov_ua.fortfall.daily.DailyReward;
import io.github.andrew_pavlov_ua.fortfall.bounty.Bounties;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.GameRules;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

public final class FortfallPlugin extends JavaPlugin {
    private Items items;
    private Backups backups;
    private Friends friends;
    private Starfall starfall;
    private FortressHearts hearts;
    private Titles titles;
    private Citadel citadel;
    private Crown crown;
    private Seasons seasons;
    private DailyReward daily;
    private io.github.andrew_pavlov_ua.fortfall.journey.Journey journey;
    private io.github.andrew_pavlov_ua.fortfall.clans.Clans clans;
    private io.github.andrew_pavlov_ua.fortfall.cases.Cases cases;
    private io.github.andrew_pavlov_ua.fortfall.store.Supporters supporters;
    private io.github.andrew_pavlov_ua.fortfall.vote.Votes votes;
    private io.github.andrew_pavlov_ua.fortfall.market.Market market;
    private io.github.andrew_pavlov_ua.fortfall.market.StarterMarket starterMarket;
    private io.github.andrew_pavlov_ua.fortfall.cosmetics.KillEffects killEffects;
    private Bounties bounties;
    private io.github.andrew_pavlov_ua.fortfall.report.RaidReport raidReport;
    private io.github.andrew_pavlov_ua.fortfall.pwarp.PlayerWarps playerWarps;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // Adds keys from newer versions (new ranks, xray) to an existing config without touching edited values.
        getConfig().options().copyDefaults(true);
        saveConfig();
        items = new Items(this);
        titles = new Titles(this);
        Recipes.registerAll(this, items);
        getServer().getPluginManager().registerEvents(Recipes.tierCheck(items), this);

        PluginManager plugins = getServer().getPluginManager();
        raidReport = new io.github.andrew_pavlov_ua.fortfall.report.RaidReport(this);
        plugins.registerEvents(raidReport, this);
        plugins.registerEvents(new RaidListener(this, items), this);
        plugins.registerEvents(new SpawnerRaids(this), this);
        plugins.registerEvents(new ItemListener(this, items), this);
        plugins.registerEvents(new StarTools(this, items), this);
        starfall = new Starfall(this);
        plugins.registerEvents(starfall, this);
        plugins.registerEvents(new Menu.ClickListener(), this);
        plugins.registerEvents(new io.github.andrew_pavlov_ua.fortfall.chat.ItemShowcase(), this);
        plugins.registerEvents(new io.github.andrew_pavlov_ua.fortfall.pvp.KillStreaks(), this);
        plugins.registerEvents(new io.github.andrew_pavlov_ua.fortfall.menus.SellMenu(this), this);
        plugins.registerEvents(new io.github.andrew_pavlov_ua.fortfall.menus.MenuItem(this), this);
        plugins.registerEvents(new XrayWatch(this), this);
        plugins.registerEvents(titles, this);
        plugins.registerEvents(new RtpCooldown(this), this);
        plugins.registerEvents(new HomeCommands(), this);
        plugins.registerEvents(new OwnCommands(), this);
        plugins.registerEvents(new io.github.andrew_pavlov_ua.fortfall.listeners.ClaimHeights(this), this);
        plugins.registerEvents(new ClaimCommands(), this);
        ClaimCommands.syncRankBonuses(this);
        // The vanilla locator bar shows where other players are, which gives raids away.
        boolean locatorBar = getConfig().getBoolean("locator-bar", false);
        getServer().getWorlds().forEach(world -> world.setGameRule(GameRules.LOCATOR_BAR, locatorBar));
        // Worlds made later (the capital) need it too.
        plugins.registerEvent(org.bukkit.event.world.WorldLoadEvent.class, new org.bukkit.event.Listener() {}, org.bukkit.event.EventPriority.NORMAL,
                (listener, event) -> ((org.bukkit.event.world.WorldLoadEvent) event).getWorld().setGameRule(GameRules.LOCATOR_BAR, locatorBar), this);
        friends = new Friends(this);
        plugins.registerEvents(friends, this);
        hearts = new FortressHearts(this);
        plugins.registerEvents(hearts, this);
        if (plugins.getPlugin("SmartSpawner") != null) {
            plugins.registerEvents(new io.github.andrew_pavlov_ua.fortfall.heart.StarSpawners(this), this); // touches SmartSpawner classes
        }
        if (plugins.getPlugin("AuctionHouse") != null) {
            io.github.andrew_pavlov_ua.fortfall.market.AhInput.install(this); // touches AuctionHouse classes, so only when installed
        }
        if (plugins.getPlugin("DonutOrders") != null) {
            io.github.andrew_pavlov_ua.fortfall.orders.OrderWindows.install(this); // touches DonutOrders classes, so only when it's installed
        }
        citadel = new Citadel(this);
        plugins.registerEvents(citadel, this);
        seasons = new Seasons(this);
        crown = new Crown(this);
        daily = new DailyReward(this);
        plugins.registerEvents(daily, this);
        clans = new io.github.andrew_pavlov_ua.fortfall.clans.Clans(this); // after friends: clanmates count as allies
        plugins.registerEvents(clans, this);
        journey = new io.github.andrew_pavlov_ua.fortfall.journey.Journey(this);
        plugins.registerEvents(journey, this);
        market = new io.github.andrew_pavlov_ua.fortfall.market.Market(this);
        starterMarket = new io.github.andrew_pavlov_ua.fortfall.market.StarterMarket(this);
        plugins.registerEvents(starterMarket, this);
        killEffects = new io.github.andrew_pavlov_ua.fortfall.cosmetics.KillEffects(this);
        plugins.registerEvents(killEffects, this);
        supporters = new io.github.andrew_pavlov_ua.fortfall.store.Supporters(this);
        cases = new io.github.andrew_pavlov_ua.fortfall.cases.Cases(this);
        plugins.registerEvents(cases, this);
        votes = new io.github.andrew_pavlov_ua.fortfall.vote.Votes(this);
        if (plugins.getPlugin("Votifier") != null) {
            plugins.registerEvents(votes, this); // touches Votifier classes, so only when it's installed
        }
        bounties = new Bounties(this);
        plugins.registerEvents(bounties, this);
        playerWarps = new io.github.andrew_pavlov_ua.fortfall.pwarp.PlayerWarps(this);
        new io.github.andrew_pavlov_ua.fortfall.tips.Tips(this);
        if (plugins.getPlugin("PlaceholderAPI") != null) {
            new io.github.andrew_pavlov_ua.fortfall.crown.CrownPlaceholders(this).register(); // touches PAPI classes, so only when installed
        }
        backups = new Backups(this);
        CommandRegistry.registerAll(this);

        if (economy() == null) {
            getLogger().warning("No Vault economy found: /shop is disabled until one is installed.");
        }
    }

    @Override
    public void onDisable() {
        if (starfall != null) {
            starfall.stop(); // don't leave a beacon and guards in the world
        }
        if (hearts != null) {
            hearts.saveIfDirty();
        }
        if (raidReport != null) {
            raidReport.save();
        }
        if (market != null) {
            market.save();
        }
    }

    public io.github.andrew_pavlov_ua.fortfall.vote.Votes votes() {
        return votes;
    }

    public io.github.andrew_pavlov_ua.fortfall.store.Supporters supporters() {
        return supporters;
    }

    public io.github.andrew_pavlov_ua.fortfall.cases.Cases cases() {
        return cases;
    }

    public io.github.andrew_pavlov_ua.fortfall.clans.Clans clans() {
        return clans;
    }

    public io.github.andrew_pavlov_ua.fortfall.journey.Journey journey() {
        return journey;
    }

    public io.github.andrew_pavlov_ua.fortfall.market.StarterMarket starterMarket() {
        return starterMarket;
    }

    public io.github.andrew_pavlov_ua.fortfall.market.Market market() {
        return market;
    }

    public io.github.andrew_pavlov_ua.fortfall.cosmetics.KillEffects killEffects() {
        return killEffects;
    }

    public io.github.andrew_pavlov_ua.fortfall.pwarp.PlayerWarps playerWarps() {
        return playerWarps;
    }

    public io.github.andrew_pavlov_ua.fortfall.report.RaidReport raidReport() {
        return raidReport;
    }

    public Bounties bounties() {
        return bounties;
    }

    public DailyReward daily() {
        return daily;
    }

    public Seasons seasons() {
        return seasons;
    }

    public Crown crown() {
        return crown;
    }

    public Citadel citadel() {
        return citadel;
    }

    public Titles titles() {
        return titles;
    }

    public FortressHearts hearts() {
        return hearts;
    }

    public Starfall starfall() {
        return starfall;
    }

    public Friends friends() {
        return friends;
    }

    public Backups backups() {
        return backups;
    }

    public Items items() {
        return items;
    }

    /** Looked up each time so an economy that registers late (Essentials) is still found. */
    public @Nullable Economy economy() {
        return getServer().getServicesManager().load(Economy.class);
    }

    public boolean isAuthenticated(Player player) {
        Plugin authMe = getServer().getPluginManager().getPlugin("AuthMe");
        return authMe == null || !authMe.isEnabled() || AuthMeApi.getInstance().isAuthenticated(player);
    }
}
