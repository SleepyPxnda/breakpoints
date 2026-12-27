package de.cloudypanda.redstonedebugger.client.ui;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

record ShapeState(Matrix3x2fc pose, List<Quad> quads, ScreenRectangle bounds, @Nullable ScreenRectangle scissorArea) implements GuiElementRenderState {
	@Override
	public void buildVertices(VertexConsumer consumer) {
		for (Quad quad : this.quads) {
			consumer.addVertexWith2DPose(this.pose, quad.left(), quad.top()).setColor(quad.color());
			consumer.addVertexWith2DPose(this.pose, quad.left(), quad.bottom()).setColor(quad.color());
			consumer.addVertexWith2DPose(this.pose, quad.right(), quad.bottom()).setColor(quad.color());
			consumer.addVertexWith2DPose(this.pose, quad.right(), quad.top()).setColor(quad.color());
		}
	}

	@Override
	public RenderPipeline pipeline() {
		return RenderPipelines.GUI;
	}

	@Override
	public TextureSetup textureSetup() {
		return TextureSetup.noTexture();
	}

	record Quad(int left, int top, int right, int bottom, int color) {
	}
}
