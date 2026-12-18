package de.streckenmesser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelTerrainRenderContext;

/**
 * Markiert die Strecke mit farbigen, halbdurchsichtigen Kästen (auch durch Wände sichtbar).
 * Grün = Start, Rot = Ende, Blau = Strecke, Gelb = alle 10 Blöcke.
 * Funktioniert ohne Partikel. Nur du siehst die Markierung.
 * Aufgebaut nach dem offiziellen Fabric-Beispiel für 26.3 (CustomRenderPipeline).
 */
public final class Markierung {

    private static final RenderPipeline DURCH_WAENDE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(Streckenmesser.MOD_ID, "pipeline/strecke_durch_waende"))
            .withDepthStencilState(Optional.empty())
            .build());

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final StagedVertexBuffer PUFFER =
        new StagedVertexBuffer(() -> "Streckenmesser Buffer", RenderType.SMALL_BUFFER_SIZE);

    /** Nur Streckenblöcke in dieser Entfernung zeichnen (Start/Ende immer) */
    private static final double SICHTWEITE = 96.0;
    /** Höchstzahl an Kästen pro Bild */
    private static final int MAX_KAESTEN = 1500;

    private static List<Kasten> kaesten = List.of();
    private static StagedVertexBuffer.Draw draw;

    private record Kasten(float x1, float y1, float z1, float x2, float y2, float z2,
                          float r, float g, float b, float a) {}

    private Markierung() {}

    public static void init() {
        LevelExtractionEvents.END_EXTRACTION.register(Markierung::sammeln);
        LevelRenderEvents.BEFORE_RENDER_PASS.register(Markierung::vorbereiten);
        LevelRenderEvents.END_MAIN.register(_ -> PUFFER.endFrame());
    }

    /** Hauptthread: aus der aktuellen Messung eine Liste von Kästen bauen. */
    private static void sammeln(LevelExtractionContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (!Messung.anzeigen || mc.player == null) {
            kaesten = List.of();
            return;
        }
        Vec3 spieler = mc.player.position();
        List<Kasten> liste = new ArrayList<>();

        BlockPos s = Messung.start;
        BlockPos e = Messung.ende;

        if (s != null && e != null) {
            int n = Messung.laenge();
            // Hauptrichtung: entlang dieser Achse wird der Balken durchgehend gezeichnet
            int achse = (Messung.dx() >= Messung.dy() && Messung.dx() >= Messung.dz()) ? 0
                      : (Messung.dy() >= Messung.dz() ? 1 : 2);
            for (int i = 1; i < n - 1 && liste.size() < MAX_KAESTEN; i++) {
                double t = (double) i / (n - 1);
                int x = (int) Math.round(s.getX() + (e.getX() - s.getX()) * t);
                int y = (int) Math.round(s.getY() + (e.getY() - s.getY()) * t);
                int z = (int) Math.round(s.getZ() + (e.getZ() - s.getZ()) * t);
                if (spieler.distanceToSqr(x + 0.5, y + 0.5, z + 0.5) > SICHTWEITE * SICHTWEITE) continue;

                if (i % 10 == 0) {
                    // jeder 10. Block: gelber Würfel zum Mitzählen
                    liste.add(wuerfel(x, y, z, 0.25f, 1f, 0.9f, 0.1f, 0.55f));
                } else {
                    // dünner blauer Balken = die Strecke
                    liste.add(balken(x, y, z, achse, 0.38f, 0.2f, 0.6f, 1f, 0.45f));
                }
            }
        }
        if (s != null) liste.add(wuerfel(s.getX(), s.getY(), s.getZ(), -0.01f, 0.1f, 1f, 0.2f, 0.4f));
        if (e != null) liste.add(wuerfel(e.getX(), e.getY(), e.getZ(), -0.01f, 1f, 0.15f, 0.1f, 0.4f));

        kaesten = List.copyOf(liste);
    }

    /** Würfel im Block (x,y,z), um "rand" nach innen geschrumpft. */
    private static Kasten wuerfel(int x, int y, int z, float rand, float r, float g, float b, float a) {
        return new Kasten(x + rand, y + rand, z + rand, x + 1 - rand, y + 1 - rand, z + 1 - rand, r, g, b, a);
    }

    /** Durchgehender dünner Balken entlang der Hauptachse. */
    private static Kasten balken(int x, int y, int z, int achse, float rand, float r, float g, float b, float a) {
        float rx = achse == 0 ? 0 : rand, ry = achse == 1 ? 0 : rand, rz = achse == 2 ? 0 : rand;
        return new Kasten(x + rx, y + ry, z + rz, x + 1 - rx, y + 1 - ry, z + 1 - rz, r, g, b, a);
    }

    private static void vorbereiten(LevelTerrainRenderContext context) {
        List<Kasten> liste = kaesten;
        if (liste.isEmpty()) {
            draw = null;
            return;
        }
        VertexFormat format = DURCH_WAENDE.getVertexFormatBinding(0);
        if (format == null) {
            draw = null;
            return;
        }
        PrimitiveTopology primitive = DURCH_WAENDE.getPrimitiveTopology();
        StagedVertexBuffer.Draw neu = PUFFER.appendDraw(format, primitive,
            primitive == PrimitiveTopology.QUADS ? RenderSystem.getProjectionType().vertexSorting() : null);

        Matrix4f matrix = new Matrix4f();
        Vec3 kamera = context.levelState().cameraRenderState.pos;
        matrix.translate((float) -kamera.x, (float) -kamera.y, (float) -kamera.z);

        VertexConsumer builder = PUFFER.getVertexBuilder(neu);
        for (Kasten k : liste) {
            kasten(matrix, builder, k);
        }
        PUFFER.upload();
        draw = neu;
    }

    /** Wird über den Mixin im LevelRenderer aufgerufen. */
    public static void zeichnen(RenderPass renderPass) {
        if (draw == null) return;
        StagedVertexBuffer.ExecuteInfo info = PUFFER.getExecuteInfo(draw);
        if (info == null) return;

        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
            .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        renderPass.pushDebugGroup(() -> "Streckenmesser");
        renderPass.setPipeline(RenderSystem.getCompiledPipeline(DURCH_WAENDE));
        RenderSystem.bindDefaultUniforms(renderPass);
        renderPass.setUniform("DynamicTransforms", transforms);
        renderPass.setVertexBuffer(0, info.vertexBuffer().slice());
        renderPass.setIndexBuffer(info.indexBuffer(), info.indexType());
        renderPass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
        renderPass.popDebugGroup();
    }

    public static void schliessen() {
        PUFFER.close();
    }

    private static void kasten(Matrix4fc m, VertexConsumer buf, Kasten k) {
        float x1 = k.x1(), y1 = k.y1(), z1 = k.z1(), x2 = k.x2(), y2 = k.y2(), z2 = k.z2();
        float r = k.r(), g = k.g(), b = k.b(), a = k.a();
        // vorne
        buf.addVertex(m, x1, y1, z2).setColor(r, g, b, a);
        buf.addVertex(m, x2, y1, z2).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z2).setColor(r, g, b, a);
        buf.addVertex(m, x1, y2, z2).setColor(r, g, b, a);
        // hinten
        buf.addVertex(m, x2, y1, z1).setColor(r, g, b, a);
        buf.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        buf.addVertex(m, x1, y2, z1).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z1).setColor(r, g, b, a);
        // links
        buf.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        buf.addVertex(m, x1, y1, z2).setColor(r, g, b, a);
        buf.addVertex(m, x1, y2, z2).setColor(r, g, b, a);
        buf.addVertex(m, x1, y2, z1).setColor(r, g, b, a);
        // rechts
        buf.addVertex(m, x2, y1, z2).setColor(r, g, b, a);
        buf.addVertex(m, x2, y1, z1).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z1).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z2).setColor(r, g, b, a);
        // oben
        buf.addVertex(m, x1, y2, z2).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z2).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z1).setColor(r, g, b, a);
        buf.addVertex(m, x1, y2, z1).setColor(r, g, b, a);
        // unten
        buf.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        buf.addVertex(m, x2, y1, z1).setColor(r, g, b, a);
        buf.addVertex(m, x2, y1, z2).setColor(r, g, b, a);
        buf.addVertex(m, x1, y1, z2).setColor(r, g, b, a);
    }
}
