package de.streckenmesser;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Liste der gespeicherten Strecken: öffnen/bearbeiten oder löschen. */
public class ListeScreen extends Screen {

    private static final int PRO_SEITE = 6;

    private int seite;
    /** Index, bei dem "Löschen" einmal geklickt wurde (zweiter Klick löscht wirklich) */
    private final int loeschenBestaetigen;

    public ListeScreen(int seite, int loeschenBestaetigen) {
        super(Component.literal("Gespeicherte Strecken"));
        this.seite = seite;
        this.loeschenBestaetigen = loeschenBestaetigen;
    }

    /** Liste neu öffnen (z. B. nach Löschen oder Blättern) */
    private void neu(int seite, int bestaetigen) {
        this.minecraft.gui.setScreen(new ListeScreen(seite, bestaetigen));
    }

    @Override
    protected void init() {
        List<Speicher.Strecke> alle = Speicher.alle();
        int seiten = Math.max(1, (alle.size() + PRO_SEITE - 1) / PRO_SEITE);
        if (seite >= seiten) seite = seiten - 1;

        int cx = this.width / 2;
        int y = 34;
        for (int i = seite * PRO_SEITE; i < Math.min(alle.size(), (seite + 1) * PRO_SEITE); i++) {
            final int index = i;
            Speicher.Strecke s = alle.get(i);
            String text = s.name + "  (" + s.laenge() + " Blöcke)";
            if (index == Messung.bearbeitet) text = "» " + text;

            this.addRenderableWidget(Button.builder(Component.literal(text), b -> {
                Messung.lade(index);
                this.minecraft.gui.setScreen(new MessScreen());
            }).bounds(cx - 155, y, 230, 20).build());

            boolean bestaetigen = loeschenBestaetigen == index;
            this.addRenderableWidget(Button.builder(
                Component.literal(bestaetigen ? "Wirklich?" : "Löschen"), b -> {
                    if (loeschenBestaetigen == index) {
                        Speicher.loeschen(index);
                        neu(seite, -1);
                    } else {
                        neu(seite, index);
                    }
                }).bounds(cx + 80, y, 75, 20).build());
            y += 24;
        }

        // Seiten blättern
        if (seiten > 1) {
            this.addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                neu(Math.max(0, seite - 1), -1);
            }).bounds(cx - 155, this.height - 52, 40, 20).build());
            this.addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                neu(Math.min(seiten - 1, seite + 1), -1);
            }).bounds(cx + 115, this.height - 52, 40, 20).build());
        }

        this.addRenderableWidget(Button.builder(Component.literal("Zurück"), b -> this.onClose())
            .bounds(cx - 75, this.height - 26, 150, 20).build());
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(new MessScreen());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        int cx = this.width / 2;
        String titel = "Gespeicherte Strecken";
        g.text(this.font, titel, cx - this.font.width(titel) / 2, 12, 0xFFFFFFFF, true);

        List<Speicher.Strecke> alle = Speicher.alle();
        if (alle.isEmpty()) {
            String t = "Noch keine Strecken gespeichert.";
            g.text(this.font, t, cx - this.font.width(t) / 2, 60, 0xFFAAAAAA, true);
        } else {
            int seiten = Math.max(1, (alle.size() + PRO_SEITE - 1) / PRO_SEITE);
            if (seiten > 1) {
                String t = "Seite " + (seite + 1) + " / " + seiten;
                g.text(this.font, t, cx - this.font.width(t) / 2, this.height - 46, 0xFFAAAAAA, true);
            }
            String tipp = "Klick auf eine Strecke zum Anzeigen und Bearbeiten";
            g.text(this.font, tipp, cx - this.font.width(tipp) / 2, 22, 0xFF777777, false);
        }
    }
}
