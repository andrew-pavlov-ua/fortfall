package io.github.andrew_pavlov_ua.fortfall.market;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shipped sell prices: crafting or cooking and selling never pays more than selling the inputs, and /sell never beats the spawner. */
class WorthBalanceTest {
    private static final Pattern LINE = Pattern.compile("^\\s+([A-Za-z_]+): ([0-9.]+)\\s*$");

    private static Map<String, Double> prices(String file, boolean spawner) throws IOException {
        Map<String, Double> prices = new HashMap<>();
        for (String line : Files.readAllLines(Path.of("..", "server", "plugins", file))) {
            Matcher m = LINE.matcher(line);
            if (m.matches()) {
                prices.put(spawner ? m.group(1).toLowerCase().replace("_", "") : m.group(1), Double.parseDouble(m.group(2)));
            }
        }
        return prices;
    }

    private static void noProfit(String what, double output, double inputs) {
        assertTrue(output <= inputs + 1e-9, what + " sells for " + output + " but its inputs sell for " + inputs);
    }

    @Test
    void noCraftAndSellLoops() throws IOException {
        Map<String, Double> w = prices("Essentials/worth.yml", false);
        noProfit("4 arrows", 4 * w.get("arrow"), w.get("feather") + w.get("flint"));
        noProfit("8 cookies", 8 * w.get("cookie"), 2 * w.get("wheat") + w.get("cocoabeans"));
        noProfit("tnt", w.get("tnt"), 5 * w.get("gunpowder") + 4 * w.get("sand"));
        noProfit("3 bone meal", 3 * w.get("bonemeal"), w.get("bone"));
        noProfit("golden apple", w.get("goldenapple"), 8 * w.get("goldingot") + w.get("apple"));
        noProfit("golden carrot", w.get("goldencarrot"), 8 * w.get("goldnugget") + w.get("carrot"));
        noProfit("clock", w.get("clock"), 4 * w.get("goldingot") + w.get("redstone"));
        noProfit("eye of ender", w.get("endereye"), w.get("enderpearl") + w.get("blazepowder"));
        noProfit("book", w.get("book"), 3 * w.get("paper") + w.get("leather"));
        noProfit("iron boots", w.get("ironboots"), 4 * w.get("ironingot"));
        noProfit("anvil", w.get("anvil"), 31 * w.get("ironingot"));
        noProfit("iron block", w.get("ironblock"), 9 * w.get("ironingot"));
        noProfit("gold block", w.get("goldblock"), 9 * w.get("goldingot"));
        noProfit("cooked chicken", w.get("cookedchicken"), w.get("chicken"));
        noProfit("baked potato", w.get("bakedpotato"), w.get("potato") + 0.01); // ~1 cent of fuel
        noProfit("sea lantern", w.get("sealantern"), 4 * w.get("prismarineshard") + 5 * w.get("prismarinecrystals"));
        noProfit("slime block", w.get("slimeblock"), 9 * w.get("slimeball"));
    }

    @Test
    void sellNeverBeatsTheSpawner() throws IOException {
        Map<String, Double> w = prices("Essentials/worth.yml", false);
        prices("SmartSpawner/sell_integration.yml", true).forEach((item, spawner) -> {
            if (w.containsKey(item) && spawner > 0) {
                assertTrue(w.get(item) <= spawner, item + ": /sell pays " + w.get(item) + ", the spawner " + spawner);
            }
        });
    }
}
