package de.streckenmesser;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Das Menü: Name, Start- und Endpunkt setzen, speichern, Ergebnis ansehen. */
public class MessScreen extends Screen {

    private static final int WEISS = 0xFFFFFFFF;
    private static final int GRAU = 0xFFAAAAAA;
    private static final int GRUEN = 0xFF55FF55;
    private static final int ORANGE = 0xFFFFAA00;
    private static final int TUERKIS = 0xFF55FFFF;
    private static final int ROT = 0xFFFF5555;

    private final EditBox[] startFelder = new EditBox[3];
    private final EditBox[] endeFelder = new EditBox[3];
    private EditBox nameFeld;
    private Button gespeichertKnopf;
    private String hinweis = "";
    private int hinweisFarbe = ROT;
    /** verhindert, dass beim Befüllen der Felder doppelt gesetzt wird */
    private boolean befuelle = false;

    public MessScreen() {
        super(Component.literal("Streckenmesser"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int links = cx - 155;
        int rechts = cx + 5;

        // --- Name ---
        nameFeld = new EditBox(this.font, cx - 100, 24, 200, 18, Component.literal("Name"));
        nameFeld.setMaxLength(40);
        this.addRenderableWidget(nameFeld);

        // --- Startpunkt ---
        for (int i = 0; i < 3; i++) {
            startFelder[i] = feld(links + i * 51, 58);
        }
        this.addRenderableWidget(Button.builder(Component.literal("Meine Position"),
            b -> setzeStart(spielerPos())).bounds(links, 80, 150, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Angeschauter Block"),
            b -> setzeStart(angeschaut())).bounds(links, 102, 150, 20).build());

        // --- Endpunkt ---
        for (int i = 0; i < 3; i++) {
            endeFelder[i] = feld(rechts + i * 51, 58);
        }
        this.addRenderableWidget(Button.builder(Component.literal("Meine Position"),
            b -> setzeEnde(spielerPos())).bounds(rechts, 80, 150, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Angeschauter Block"),
            b -> setzeEnde(angeschaut())).bounds(rechts, 102, 150, 20).build());

        // --- Aktionen ---
        this.addRenderableWidget(Button.builder(markierungText(), b -> {
            Messung.anzeigen = !Messung.anzeigen;
            b.setMessage(markierungText());
        }).bounds(links, 130, 150, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Neue Strecke"), b -> {
            Messung.reset();
            zeige("", ROT);
            fuelleFelder();
        }).bounds(rechts, 130, 150, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Speichern"), b -> speichern())
            .bounds(links, 152, 150, 20).build());

        gespeichertKnopf = Button.builder(gespeichertText(),
            b -> this.minecraft.gui.setScreen(new ListeScreen(0, -1)))
            .bounds(rechts, 152, 150, 20).build();
        this.addRenderableWidget(gespeichertKnopf);

        this.addRenderableWidget(Button.builder(Component.literal("Fertig"), b -> this.onClose())
            .bounds(cx - 75, this.height - 26, 150, 20).build());

        fuelleFelder();

        // Eingaben werden sofort übernommen
        nameFeld.setResponder(s -> { if (!befuelle) Messung.name = s; });
        for (EditBox f : startFelder) f.setResponder(s -> ausFeldern(true));
        for (EditBox f : endeFelder) f.setResponder(s -> ausFeldern(false));
    }

    private EditBox feld(int x, int y) {
        EditBox box = new EditBox(this.font, x, y, 48, 18, Component.literal("Koordinate"));
        box.setMaxLength(9);
        this.addRenderableWidget(box);
        return box;
    }

    private Component gespeichertText() {
        return Component.literal("Gespeicherte (" + Speicher.alle().size() + ")");
    }

    private Component markierungText() {
        return Component.literal("Markierung: " + (Messung.anzeigen ? "AN" : "AUS"));
    }

    private void zeige(String text, int farbe) {
        hinweis = text;
        hinweisFarbe = farbe;
    }

    private void speichern() {
        if (!Messung.fertig()) {
            zeige("Erst Start und Ende setzen.", ROT);
            return;
        }
        String name = Messung.name == null || Messung.name.isBlank()
            ? "Strecke " + (Speicher.alle().size() + 1)
            : Messung.name.trim();
        Messung.name = name;

        if (Messung.bearbeitet >= 0 && Messung.bearbeitet < Speicher.alle().size()) {
            Speicher.Strecke s = Speicher.alle().get(Messung.bearbeitet);
            s.name = name;
            s.setze(Messung.start, Messung.ende);
            zeige("Änderungen an \"" + name + "\" gespeichert.", GRUEN);
        } else {
            Speicher.alle().add(new Speicher.Strecke(name, Messung.start, Messung.ende));
            Messung.bearbeitet = Speicher.alle().size() - 1;
            zeige("\"" + name + "\" gespeichert.", GRUEN);
        }
        Speicher.speichern();
        // Name und Zähler im Menü aktualisieren
        befuelle = true;
        nameFeld.setValue(name);
        befuelle = false;
        gespeichertKnopf.setMessage(gespeichertText());
    }

    private BlockPos spielerPos() {
        return this.minecraft.player == null ? null : this.minecraft.player.blockPosition();
    }

    private BlockPos angeschaut() {
        HitResult hit = this.minecraft.hitResult;
        if (hit instanceof BlockHitResult bhr && hit.getType() == HitResult.Type.BLOCK) {
            return bhr.getBlockPos().immutable();
        }
        zeige("Du schaust gerade keinen Block an.", ROT);
        return null;
    }

    private void setzeStart(BlockPos pos) {
        if (pos == null) return;
        Messung.start = pos;
        zeige("", ROT);
        fuelleFelder();
    }

    private void setzeEnde(BlockPos pos) {
        if (pos == null) return;
        Messung.ende = pos;
        zeige("", ROT);
        fuelleFelder();
    }

    private void fuelleFelder() {
        befuelle = true;
        nameFeld.setValue(Messung.name == null ? "" : Messung.name);
        schreibe(startFelder, Messung.start);
        schreibe(endeFelder, Messung.ende);
        befuelle = false;
    }

    private static void schreibe(EditBox[] felder, BlockPos p) {
        if (p == null) {
            for (EditBox f : felder) f.setValue("");
        } else {
            felder[0].setValue(String.valueOf(p.getX()));
            felder[1].setValue(String.valueOf(p.getY()));
            felder[2].setValue(String.valueOf(p.getZ()));
        }
    }

    private void ausFeldern(boolean istStart) {
        if (befuelle) return;
        EditBox[] f = istStart ? startFelder : endeFelder;
        try {
            BlockPos p = new BlockPos(
                Integer.parseInt(f[0].getValue().trim()),
                Integer.parseInt(f[1].getValue().trim()),
                Integer.parseInt(f[2].getValue().trim()));
            if (istStart) Messung.start = p; else Messung.ende = p;
        } catch (NumberFormatException e) {
            // noch nicht alle drei Zahlen eingetragen
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false; // Markierung bleibt sichtbar, während das Menü offen ist
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);

        int cx = this.width / 2;
        int links = cx - 155;
        int rechts = cx + 5;

        String titel = Messung.bearbeitet >= 0 ? "Streckenmesser – bearbeiten" : "Streckenmesser – neue Strecke";
        mitte(g, titel, cx, 8, WEISS);
        g.text(this.font, "Name:", cx - 100 - this.font.width("Name: ") - 2, 29, GRAU, true);
        g.text(this.font, "Startpunkt  (X  Y  Z)", links, 47, GRUEN, true);
        g.text(this.font, "Endpunkt  (X  Y  Z)", rechts, 47, ORANGE, true);

        int y = 180;
        if (Messung.fertig()) {
            mitte(g, "Länge: " + Messung.laenge() + " Blöcke  (Start + Ende mitgezählt)", cx, y, GRUEN);
            String zeile2 = String.format("Luftlinie: %.1f", Messung.luftlinie());
            int achsen = (Messung.dx() > 0 ? 1 : 0) + (Messung.dy() > 0 ? 1 : 0) + (Messung.dz() > 0 ? 1 : 0);
            if (achsen > 1) zeile2 += "   Laufweg: " + Messung.laufweg();
            mitte(g, zeile2, cx, y + 12, WEISS);
            mitte(g, "X: " + Messung.dx() + "   Y: " + Messung.dy() + "   Z: " + Messung.dz(), cx, y + 24, TUERKIS);
        } else {
            mitte(g, "Setze einen Start- und einen Endpunkt.", cx, y, GRAU);
        }

        if (!hinweis.isEmpty()) {
            mitte(g, hinweis, cx, this.height - 40, hinweisFarbe);
        }
    }

    private void mitte(GuiGraphicsExtractor g, String text, int cx, int y, int farbe) {
        g.text(this.font, text, cx - this.font.width(text) / 2, y, farbe, true);
    }
}
