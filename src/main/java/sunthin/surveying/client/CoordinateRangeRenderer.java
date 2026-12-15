package sunthin.surveying.client;

import java.util.List;
import java.util.OptionalDouble;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import sunthin.surveying.KnownCoordinate;

@EventBusSubscriber(value = Dist.CLIENT)
public final class CoordinateRangeRenderer {
    public static boolean renderCoordinateRange;
    private static int borderState;

    // Line render type with depth test disabled, so the range outlines are visible through walls.
    private static final RenderType LINES_NO_DEPTH = RenderType.create(
            "surveying_coordinate_range",
            DefaultVertexFormat.POSITION_COLOR_NORMAL,
            VertexFormat.Mode.LINES,
            1536,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
                    .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.empty()))
                    .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setOutputState(RenderStateShard.ITEM_ENTITY_TARGET)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                    .createCompositeState(false)
    );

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
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer vertexConsumer = bufferSource.getBuffer(LINES_NO_DEPTH);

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
            LevelRenderer.renderLineBox(poseStack, vertexConsumer, box, 0.0F, 1.0F, 0.0F, 1.0F);
        }

        poseStack.popPose();
        RenderSystem.disableDepthTest();
        bufferSource.endBatch(LINES_NO_DEPTH);
        RenderSystem.enableDepthTest();
    }

    // F3+G cycles: chunk border -> coordinate control border -> off.
    public static void cycleBorderState(DebugRenderer debugRenderer) {
        borderState = (borderState + 1) % 3;
        switch (borderState) {
            case 1 -> {
                debugRenderer.renderChunkborder = true;
                renderCoordinateRange = false;
                showDebugMessage("debug.surveying.chunk_border_on");
            }
            case 2 -> {
                debugRenderer.renderChunkborder = false;
                renderCoordinateRange = true;
                showDebugMessage("debug.surveying.coordinate_border_on");
            }
            default -> {
                debugRenderer.renderChunkborder = false;
                renderCoordinateRange = false;
                showDebugMessage("debug.surveying.border_off");
            }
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
