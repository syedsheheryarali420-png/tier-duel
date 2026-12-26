package tierduel;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import java.util.*;

public class TierScreen extends Screen {
    private static final String[][] MODES = {{"sword","Sword"},{"axe","Axe"},{"uhc","UHC"},{"pot","Pot"},
        {"nethop","NethOP"},{"smp","SMP"},{"vanilla","Vanilla"},{"mace","Mace"}};
    private static final int[] ROUNDS = {1, 3, 5, 10};
    private static int mode, round = 1, page;
    private static long lastSend;
    private int seen = -1, ticks;
    private final List<String> labels = new ArrayList<>();

    private record Row(String name, Tiers.Rank rank) {}

    TierScreen() { super(Text.literal("TierDuel")); }

    @Override
    protected void init() {
        seen = Tiers.version;
        labels.clear();
        int w = Math.min(60, (width - 10) / MODES.length);
        int left = (width - w * MODES.length) / 2;
        for (int i = 0; i < MODES.length; i++) {
            int n = i;
            ButtonWidget tab = button(MODES[i][1], left + i * w, 22, w - 2, () -> { mode = n; page = 0; clearAndInit(); });
            tab.active = i != mode;
        }
        button("Round: first to " + ROUNDS[round], width / 2 - 65, 46, 130,
            () -> { round = (round + 1) % ROUNDS.length; clearAndInit(); });

        List<Row> rows = new ArrayList<>();
        if (client.getNetworkHandler() != null) {
            for (PlayerListEntry p : client.getNetworkHandler().getPlayerList()) {
                UUID id = p.getProfile().getId();
                // version 4 = real Mojang account, this skips NPCs
                if (id.version() != 4 || id.equals(client.player.getUuid())) continue;
                Tiers.request(id);
                Tiers.Rank r = Tiers.CACHE.getOrDefault(id, Map.of()).get(MODES[mode][0]);
                if (r != null) rows.add(new Row(p.getProfile().getName(), r));
            }
        }
        rows.sort(Comparator.comparingInt((Row r) -> r.rank().order()).thenComparing(Row::name));

        int perPage = Math.max(1, (height - 120) / 22);
        int pages = Math.max(1, (rows.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        int y = 72;
        for (Row row : rows.subList(page * perPage, Math.min(rows.size(), (page + 1) * perPage))) {
            labels.add(row.rank().label() + "  " + row.name());
            button("Send msg", width / 2 + 20, y, 70, () -> message(row.name()));
            button("Duel", width / 2 + 94, y, 50, () -> command("duelCommand", row.name(), ""));
            y += 22;
        }
        button("<", width / 2 - 60, height - 26, 20, () -> { page = Math.max(0, page - 1); clearAndInit(); });
        button(">", width / 2 + 40, height - 26, 20, () -> { page++; clearAndInit(); });
    }

    private ButtonWidget button(String text, int x, int y, int w, Runnable action) {
        return addDrawableChild(ButtonWidget.builder(Text.literal(text), b -> action.run())
            .dimensions(x, y, w, 20).build());
    }

    private void message(String name) {
        command("msgCommand", name, "Hi! would you like to run a quick 1v1 in "
            + MODES[mode][1] + " and first to " + ROUNDS[round]);
    }

    private void command(String key, String name, String message) {
        long now = System.currentTimeMillis();
        if (now - lastSend < 3000 || client.getNetworkHandler() == null) return;
        lastSend = now;
        client.getNetworkHandler().sendChatCommand(TierDuel.CONFIG.getProperty(key)
            .replace("%player%", name).replace("%message%", message));
        close();
    }

    @Override
    public void tick() {
        // refresh at most twice a second while results arrive
        if (++ticks % 10 == 0 && seen != Tiers.version) clearAndInit();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, "Tier tested players in this server", width / 2, 8, 0xFFFFFF);
        int y = 78;
        for (String s : labels) { ctx.drawTextWithShadow(textRenderer, s, width / 2 - 140, y, 0xFFFFFF); y += 22; }
        String status = Tiers.pending() > 0 ? "Scanning... " + Tiers.pending() + " left"
            : !Tiers.error.isEmpty() ? Tiers.error : labels.isEmpty() ? "Nobody tested in this mode" : "";
        ctx.drawCenteredTextWithShadow(textRenderer, status, width / 2, height - 42, 0xAAAAAA);
    }

    @Override
    public boolean shouldPause() { return false; }
}
