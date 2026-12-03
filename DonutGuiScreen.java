package com.nightfall.gui;

import com.nightfall.core.Category;
import com.nightfall.core.ConfigManager;
import com.nightfall.core.Module;
import com.nightfall.core.ModuleManager;
import com.nightfall.core.Setting;
import com.nightfall.modules.DonutModules;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Separate Donut SMP screen. Open with Right Ctrl. Modules are split across two columns. */
public class DonutGuiScreen extends Screen {
    private static final int PANEL_W = 168;
    private static final int HEADER_H = 16;
    private static final int ROW_H = 14;
    private static final int SETTING_H = 12;
    private static final int LEFT = 12;
    private static final int TOP = 28;
    private static final int GAP = 12;
    private static final int ACCENT = 0xFFFF8FCB;

    private static final Set<Module> EXPANDED = new HashSet<>();
    private int scroll;

    public DonutGuiScreen() {
        super(Component.literal("Donut SMP"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private List<Module> modules() {
        return ModuleManager.INSTANCE.inCategory(Category.DONUT);
    }

    private int columnX(int column) {
        return LEFT + column * (PANEL_W + GAP);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.fill(0, 0, this.width, this.height, 0xAA140810);
        g.drawString(this.font, "Donut SMP", LEFT, 8, ACCENT);
        g.drawString(this.font, "left: toggle   right: settings   scroll   Right Shift = main GUI", LEFT + 78, 8, 0xFFAA8899);

        List<Module> modules = modules();
        int mid = (modules.size() + 1) / 2;
        String hovered = null;
        hovered = drawColumn(g, mouseX, mouseY, modules, 0, mid, 0, hovered);
        drawColumn(g, mouseX, mouseY, modules, mid, modules.size(), 1, hovered);

        int clearX = columnX(1);
        int clearY = this.height - 22;
        boolean clearOver = inside(mouseX, mouseY, clearX, clearY, 72, ROW_H);
        g.fill(clearX, clearY, clearX + 72, clearY + ROW_H, clearOver ? 0xE05A2038 : 0xE02A1520);
        g.drawString(this.font, "Clear log", clearX + 6, clearY + 3, 0xFFFFFFFF);

        int logX = columnX(1) + 80;
        g.drawString(this.font, "Stash", logX, this.height - 36, ACCENT);
        int logY = this.height - 24;
        List<String> log = DonutModules.StashFinder.log();
        int shown = 0;
        for (int i = log.size() - 1; i >= 0 && shown < 2; i--) {
            g.drawString(this.font, log.get(i), logX, logY, 0xFFFFF1C2);
            logY -= 11;
            shown++;
        }
    }

    private String drawColumn(GuiGraphics g, int mouseX, int mouseY, List<Module> modules,
                              int from, int to, int column, String hovered) {
        int x = columnX(column);
        int y = TOP - scroll;
        g.fill(x, TOP - HEADER_H, x + PANEL_W, TOP, 0xFF2A1020);
        g.drawString(this.font, column == 0 ? "Modules" : "More", x + 6, TOP - HEADER_H + 4, 0xFFFFFFFF);
        for (int i = from; i < to; i++) {
            Module module = modules.get(i);
            if (y + ROW_H > TOP && y < this.height - 28) {
                boolean over = inside(mouseX, mouseY, x, y, PANEL_W, ROW_H);
                int background = module.isEnabled() ? 0xE07A2458 : (over ? 0xE04A2038 : 0xE01A0E16);
                g.fill(x, y, x + PANEL_W, y + ROW_H, background);
                g.drawString(this.font, module.name, x + 6, y + 3, module.isEnabled() ? 0xFFFFE0F0 : 0xFFC8B0C0);
                if (!module.getSettings().isEmpty()) {
                    g.drawString(this.font, EXPANDED.contains(module) ? "-" : "+", x + PANEL_W - 10, y + 3, 0xFFAA8899);
                }
                if (over) {
                    hovered = module.description;
                }
            }
            y += ROW_H;
            if (EXPANDED.contains(module)) {
                for (Setting<?> setting : module.getSettings()) {
                    if (y + SETTING_H > TOP && y < this.height - 28) {
                        boolean settingOver = inside(mouseX, mouseY, x, y, PANEL_W, SETTING_H);
                        g.fill(x, y, x + PANEL_W, y + SETTING_H, settingOver ? 0xE03A1828 : 0xE0150C12);
                        g.drawString(this.font, setting.name, x + 10, y + 2, 0xFFD8C0D0);
                        String value = setting.display();
                        g.drawString(this.font, value, x + PANEL_W - this.font.width(value) - 6, y + 2, ACCENT);
                    }
                    y += SETTING_H;
                }
            }
        }
        if (hovered != null) {
            g.drawString(this.font, hovered, 6, this.height - 12, 0xFFFFFFFF);
        }
        return hovered;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        List<Module> modules = modules();
        int mid = (modules.size() + 1) / 2;
        if (clickColumn(mx, my, button, modules, 0, mid, 0)) {
            return true;
        }
        if (clickColumn(mx, my, button, modules, mid, modules.size(), 1)) {
            return true;
        }
        if (inside(mx, my, columnX(1), this.height - 22, 72, ROW_H)) {
            DonutModules.StashFinder.clearLog();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean clickColumn(double mx, double my, int button, List<Module> modules, int from, int to, int column) {
        int x = columnX(column);
        int y = TOP - scroll;
        for (int i = from; i < to; i++) {
            Module module = modules.get(i);
            if (inside(mx, my, x, y, PANEL_W, ROW_H) && y >= TOP && y < this.height - 28) {
                if (button == 0) {
                    module.toggle();
                } else if (button == 1 && !EXPANDED.remove(module)) {
                    EXPANDED.add(module);
                }
                return true;
            }
            y += ROW_H;
            if (EXPANDED.contains(module)) {
                for (Setting<?> setting : module.getSettings()) {
                    if (inside(mx, my, x, y, PANEL_W, SETTING_H) && y >= TOP && y < this.height - 28) {
                        setting.click(button);
                        return true;
                    }
                    y += SETTING_H;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll = Math.max(0, scroll - (int) Math.signum(vertical) * ROW_H);
        return true;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void removed() {
        ConfigManager.save();
    }
}
