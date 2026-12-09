package com.mobsouls.client;

import com.mobsouls.MobSouls;
import com.mobsouls.ability.MobStats;
import com.mobsouls.item.SoulItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.registry.Registries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SoulMenuScreen extends Screen {
    private static final int PANEL_W = 320;
    private static final int PANEL_H = 190;
    private static final int FRAME = 0xFF0A1420;
    private static final int BORDER = 0xFF4FD8FF;
    private static final int SECTION = 0xFF0E1E30;
    private static final int SECTION_BORDER = 0xFF2FA8CC;

    private static final int[] SOUL_OVERLAYS = {0x3830C8FF, 0x389040FF, 0x38C848C8};

    private final boolean creative;
    private List<Identifier> soulIds = new ArrayList<>();
    private final List<ItemStack> soulStacks = new ArrayList<>();
    private final Map<Identifier, LivingEntity> renderCache = new HashMap<>();

    private static boolean showAll = false;
    private static int savedScroll = 0;
    private static String savedSelectedId;

    private int x0;
    private int y0;
    private int selected = -1;
    private int scroll = 0;
    private ButtonWidget transformButton;
    private ButtonWidget prevButton;
    private ButtonWidget nextButton;

    private int soulAreaX;
    private int soulAreaY;
    private int soulAreaW = 84;
    private int soulAreaH = 112;
    private int mobAreaX;
    private int mobAreaY;
    private int mobAreaW = 126;
    private int mobAreaH = 78;
    private int infoX;
    private int infoY;
    private int rowY;
    private int visibleSlots;

    public SoulMenuScreen(boolean creative) {
        super(Text.translatable("gui.mobsouls.title"));
        this.creative = creative;
        if (creative) {
            showAll = true;
        }
    }

    public SoulMenuScreen() {
        this(false);
    }

    @Override
    protected void init() {
        x0 = (this.width - PANEL_W) / 2;
        y0 = (this.height - PANEL_H) / 2;

        soulAreaX = x0 + 92;
        soulAreaY = y0 + 28;
        mobAreaX = x0 + 186;
        mobAreaY = y0 + 28;
        infoX = x0 + 190;
        infoY = mobAreaY + mobAreaH + 8;
        rowY = y0 + PANEL_H - 26;
        visibleSlots = (PANEL_W - 48) / 18;

        soulIds = showAll ? allMobIds() : new ArrayList<>(ClientSoulData.souls);
        soulStacks.clear();
        for (Identifier id : soulIds) {
            soulStacks.add(SoulItem.forMob(Registries.ENTITY_TYPE.get(id)));
        }
        selected = -1;
        if (savedSelectedId != null) {
            for (int i = 0; i < soulIds.size(); i++) {
                if (soulIds.get(i).toString().equals(savedSelectedId)) {
                    selected = i;
                    break;
                }
            }
        }
        if (selected < 0 && !soulIds.isEmpty()) {
            selected = 0;
        }
        scroll = MathHelper.clamp(savedScroll, 0, Math.max(0, soulIds.size() - visibleSlots));

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.mobsouls.transform"), b -> transform())
                .dimensions(x0 + 10, y0 + 30, 70, 18).build());
        transformButton = (ButtonWidget) this.children().get(this.children().size() - 1);
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.mobsouls.player"), b -> MobSoulsClient.sendMorph(""))
                .dimensions(x0 + 10, y0 + 50, 70, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.mobsouls.variation"), b -> cycleVariation())
                .dimensions(x0 + 10, y0 + 70, 70, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.mobsouls.all_souls"), b -> toggleShowAll())
                .dimensions(x0 + 10, y0 + 90, 70, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("X"), b -> close())
                .dimensions(x0 + 10, y0 + 112, 70, 14).build());
        prevButton = addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> scrollBy(-1))
                .dimensions(x0 + 6, rowY - 4, 14, 22).build());
        nextButton = addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> scrollBy(1))
                .dimensions(x0 + PANEL_W - 20, rowY - 4, 14, 22).build());

        refreshTransformButton();
        refreshScrollButtons();
    }

    private void scrollBy(int direction) {
        int maxScroll = Math.max(0, soulIds.size() - visibleSlots);
        scroll = MathHelper.clamp(scroll + direction, 0, maxScroll);
        refreshScrollButtons();
    }

    private void refreshScrollButtons() {
        int maxScroll = Math.max(0, soulIds.size() - visibleSlots);
        if (prevButton != null) {
            prevButton.active = scroll > 0;
        }
        if (nextButton != null) {
            nextButton.active = scroll < maxScroll;
        }
    }

    public static List<Identifier> allMobIds() {
        MinecraftClient client = MinecraftClient.getInstance();
        List<Identifier> ids = new ArrayList<>();
        if (client.world == null) {
            return ids;
        }
        for (EntityType<?> type : Registries.ENTITY_TYPE) {
            Entity entity = type.create(client.world);
            if (entity instanceof LivingEntity && !(entity instanceof PlayerEntity)) {
                ids.add(Registries.ENTITY_TYPE.getId(type));
            }
            if (entity != null) {
                entity.setRemoved(Entity.RemovalReason.DISCARDED);
            }
        }
        ids.sort(Comparator.comparing(id -> SoulItem.mobName(id).getString()));
        return ids;
    }

    private void refreshTransformButton() {
        if (transformButton != null) {
            transformButton.active = selected >= 0;
        }
    }

    private void transform() {
        if (selected < 0 || selected >= soulIds.size()) {
            return;
        }
        MobSoulsClient.sendMorph(soulIds.get(selected).toString());
    }

    private void cycleVariation() {
        MobSoulsClient.soulStyle = (MobSoulsClient.soulStyle + 1) % SOUL_OVERLAYS.length;
    }

    private void toggleShowAll() {
        showAll = !showAll;
        savedSelectedId = selected >= 0 && selected < soulIds.size()
                ? soulIds.get(selected).toString() : null;
        rebuildList();
    }

    private void rebuildList() {
        soulIds = showAll ? allMobIds() : new ArrayList<>(ClientSoulData.souls);
        soulStacks.clear();
        for (Identifier id : soulIds) {
            soulStacks.add(SoulItem.forMob(Registries.ENTITY_TYPE.get(id)));
        }
        selected = -1;
        if (savedSelectedId != null) {
            for (int i = 0; i < soulIds.size(); i++) {
                if (soulIds.get(i).toString().equals(savedSelectedId)) {
                    selected = i;
                    break;
                }
            }
        }
        if (selected < 0 && !soulIds.isEmpty()) {
            selected = 0;
        }
        scroll = MathHelper.clamp(scroll, 0, Math.max(0, soulIds.size() - visibleSlots));
        refreshTransformButton();
        refreshScrollButtons();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        context.fill(x0, y0, x0 + PANEL_W, y0 + PANEL_H, FRAME);
        drawBorder(context, x0, y0, PANEL_W, PANEL_H, BORDER);

        context.drawCenteredTextWithShadow(this.textRenderer, this.title, x0 + PANEL_W / 2, y0 + 8, 0xFFBFF3FF);

        Text formName = ClientSoulData.morph == null
                ? Text.translatable("gui.mobsouls.player").formatted(Formatting.AQUA)
                : SoulItem.mobName(ClientSoulData.morph).formatted(Formatting.AQUA);
        context.drawTextWithShadow(this.textRenderer,
                Text.translatable("gui.mobsouls.current_form", formName), x0 + 96, y0 + 18, 0xFF9ADCFF);

        renderSoulSection(context, delta);
        renderMobSection(context);
        renderSoulRow(context, mouseX, mouseY);

        super.render(context, mouseX, mouseY, delta);
    }

    private void renderSoulSection(DrawContext context, float delta) {
        drawPanel(context, soulAreaX, soulAreaY, soulAreaW, soulAreaH);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("gui.mobsouls.soul_caption"),
                soulAreaX + soulAreaW / 2, soulAreaY - 10, 0xFF6FE0FF);

        Identifier mobId = selected >= 0 ? soulIds.get(selected) : null;
        if (mobId == null) {
            return;
        }
        LivingEntity entity = getRenderEntity(mobId);
        if (entity == null) {
            return;
        }
        long time = client.world == null ? 0 : client.world.getTime();
        float bob = MathHelper.sin(time % 1000L * 0.08f) * 3.0f;
        float cx = soulAreaX + soulAreaW / 2.0f;
        float cy = soulAreaY + soulAreaH / 2.0f + bob;
        float scale = Math.min(30.0f, 60.0f / Math.max(1.0f, entity.getHeight()));
        EntityGuiRenderer.drawLivingEntity(context.getMatrices(), entity, cx, cy, scale, 40.0f);
        context.fill(soulAreaX, soulAreaY, soulAreaX + soulAreaW, soulAreaY + soulAreaH,
                SOUL_OVERLAYS[MobSoulsClient.soulStyle]);
        drawBorder(context, soulAreaX, soulAreaY, soulAreaW, soulAreaH,
                SOUL_OVERLAYS[MobSoulsClient.soulStyle] | 0xFF000000);
    }

    private void renderMobSection(DrawContext context) {
        drawPanel(context, mobAreaX, mobAreaY, mobAreaW, mobAreaH);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("gui.mobsouls.mob_caption"),
                mobAreaX + mobAreaW / 2, mobAreaY - 10, 0xFF6FE0FF);

        if (selected < 0) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.translatable("gui.mobsouls.select_hint").formatted(Formatting.GRAY),
                    mobAreaX + mobAreaW / 2, mobAreaY + mobAreaH / 2 - 4, 0xFFAAAAAA);
            return;
        }
        Identifier mobId = soulIds.get(selected);
        LivingEntity entity = getRenderEntity(mobId);
        if (entity != null) {
            float cx = mobAreaX + mobAreaW / 2.0f;
            float cy = mobAreaY + mobAreaH - 6.0f;
            float scale = Math.min(40.0f, 74.0f / Math.max(1.0f, entity.getHeight()));
            EntityGuiRenderer.drawLivingEntity(context.getMatrices(), entity, cx, cy, scale, -5.0f);
        }

        MobStats stats = ClientSoulData.stats(mobId);
        int y = infoY;
        context.drawTextWithShadow(this.textRenderer,
                Text.translatable("gui.mobsouls.info_hearts", stats.hearts()).formatted(Formatting.RED),
                infoX, y, 0xFFFFFFFF);
        y += 11;
        context.drawTextWithShadow(this.textRenderer,
                Text.translatable("gui.mobsouls.info_damage", String.format("%.1f", stats.attackDamage())),
                infoX, y, 0xFFFFA040);
        y += 11;
        context.drawTextWithShadow(this.textRenderer,
                Text.translatable("gui.mobsouls.info_ability", stats.ability().name().formatted(Formatting.AQUA)),
                infoX, y, 0xFFFFFFFF);
        y += 11;
        for (OrderedText line : this.textRenderer.wrapLines(stats.ability().description(), mobAreaW - 8)) {
            if (y > y0 + PANEL_H - 32) {
                break;
            }
            context.drawTextWithShadow(this.textRenderer, line, infoX, y, 0xFF88B8CC);
            y += 10;
        }
    }

    private void renderSoulRow(DrawContext context, int mouseX, int mouseY) {
        drawPanel(context, x0 + 6, rowY - 4, PANEL_W - 12, 22);
        for (int i = 0; i < soulIds.size(); i++) {
            int slot = i - scroll;
            if (slot < 0 || slot >= visibleSlots) {
                continue;
            }
            int ix = rowX() + slot * 18;
            if (i == selected) {
                context.fill(ix - 1, rowY - 1, ix + 17, rowY + 17, 0x66FFFFFF);
            }
            context.drawItem(soulStacks.get(i), ix, rowY);
        }
        if (soulIds.isEmpty()) {
            context.drawTextWithShadow(this.textRenderer,
                    Text.translatable("gui.mobsouls.no_souls").formatted(Formatting.GRAY),
                    rowX() + 2, rowY + 5, 0xFF888888);
        }
    }

    private int rowX() {
        return x0 + 24;
    }

    private LivingEntity getRenderEntity(Identifier mobId) {
        return renderCache.computeIfAbsent(mobId, id -> {
            EntityType<?> type = Registries.ENTITY_TYPE.get(id);
            if (MinecraftClient.getInstance().world == null) {
                return null;
            }
            return (LivingEntity) type.create(MinecraftClient.getInstance().world);
        });
    }

    private void drawPanel(DrawContext context, int x, int y, int w, int h) {
        context.fill(x, y, x + w, y + h, SECTION);
        drawBorder(context, x, y, w, h, SECTION_BORDER);
    }

    private void drawBorder(DrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x, y, x + w, y + 1, color);
        context.fill(x, y + h - 1, x + w, y + h, color);
        context.fill(x, y, x + 1, y + h, color);
        context.fill(x + w - 1, y, x + w, y + h, color);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < soulIds.size(); i++) {
            int slot = i - scroll;
            if (slot < 0 || slot >= visibleSlots) {
                continue;
            }
            int ix = rowX() + slot * 18;
            if (mouseX >= ix && mouseX < ix + 16 && mouseY >= rowY && mouseY < rowY + 16) {
                selected = i;
                refreshTransformButton();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        int maxScroll = Math.max(0, soulIds.size() - visibleSlots);
        int newScroll = MathHelper.clamp(scroll - (int) Math.signum(amount), 0, maxScroll);
        if (newScroll != scroll) {
            scroll = newScroll;
            refreshScrollButtons();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        super.removed();
        savedScroll = scroll;
        savedSelectedId = selected >= 0 && selected < soulIds.size()
                ? soulIds.get(selected).toString() : null;
        for (LivingEntity entity : renderCache.values()) {
            if (entity != null) {
                entity.setRemoved(Entity.RemovalReason.DISCARDED);
            }
        }
        renderCache.clear();
    }
}
