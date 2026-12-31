package sunthin.surveying.client;

import java.util.List;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import sunthin.surveying.KnownCoordinate;
import sunthin.surveying.mixin.DebugRendererAccessor;

@Mod.EventBusSubscriber(value = Dist.CLIENT)
public final class CoordinateRangeRenderer {
    public static boolean renderCoordinateRange;
    private static int borderState;

    private CoordinateRangeRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !renderCoordinateRange) {
            return;
        }

        List<KnownCoordinate> coordinates = SurveyingClientConfig.getCoordinates();
        double range = SurveyingClientConfig.getCoordinateRange();
        if (coordinates.isEmpty()) {
            return;
        }

        int renderDistance = mc.options.renderDistance().get() * 16;
        BlockPos playerPos = mc.player.blockPosition();
        PoseStack poseStack = event.getPoseStack();
        Vec3 camPos = event.getCamera().getPosition();

        // Manually render the range outlines as see-through green lines (no depth test),
        // avoiding the need for a custom RenderType built from protected RenderStateShard fields.
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);

        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder builder = tesselator.getBuilder();
        builder.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        for (KnownCoordinate coordinate : coordinates) {
            BlockPos pos = coordinate.pos();
            if (Math.abs(pos.getX() - playerPos.getX()) > renderDistance
                    || Math.abs(pos.getZ() - playerPos.getZ()) > renderDistance) {
                continue;
            }
            double r = range;
            AABB box = new AABB(
                    pos.getX() - r, pos.getY() - r, pos.getZ() - r,
                    pos.getX() + r + 1, pos.getY() + r + 1, pos.getZ() + r + 1
            );
            LevelRenderer.renderLineBox(poseStack, builder, box, 0.0F, 1.0F, 0.0F, 1.0F);
        }
        poseStack.popPose();

        tesselator.end();

        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
    }

    // F3+G cycles: chunk border -> coordinate control border -> off.
    public static void cycleBorderState(DebugRenderer debugRenderer) {
        borderState = (borderState + 1) % 3;
        DebugRendererAccessor accessor = (DebugRendererAccessor) debugRenderer;
        switch (borderState) {
            case 1:
                accessor.setRenderChunkborder(true);
                renderCoordinateRange = false;
                showDebugMessage("debug.surveying.chunk_border_on");
                break;
            case 2:
                accessor.setRenderChunkborder(false);
                renderCoordinateRange = true;
                showDebugMessage("debug.surveying.coordinate_border_on");
                break;
            default:
                accessor.setRenderChunkborder(false);
                renderCoordinateRange = false;
                showDebugMessage("debug.surveying.border_off");
                break;
        }
    }

    private static void showDebugMessage(String key) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui != null) {
            mc.gui.getChat().addMessage(
                    Component.empty()
                            .append(Component.translatable("debug.prefix").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                            .append(CommonComponents.SPACE)
                            .append(Component.translatable(key))
            );
        }
    }
}
