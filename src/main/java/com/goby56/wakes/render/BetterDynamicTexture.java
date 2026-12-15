package com.goby56.wakes.render;

import com.goby56.wakes.WakesClient;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.TextureHandle;

import java.nio.ByteBuffer;
import java.util.function.Supplier;

public class BetterDynamicTexture implements TextureHandle, AutoCloseable {
    private final NativeImage pixels;
    private GpuTexture texture;
    private GpuTextureView textureView;
    private GpuSampler sampler;

    public BetterDynamicTexture(Supplier<String> supplier, NativeImage nativeImage) {
        this.pixels = nativeImage;
        this.createTexture(supplier);
    }

    private void createTexture(Supplier<String> supplier) {
        GpuDevice gpuDevice = RenderSystem.getDevice();
        this.texture = gpuDevice.createTexture(supplier, 5, GpuFormat.RGBA8_UNORM, this.pixels.getWidth(), this.pixels.getHeight(), 1, 1);
        this.sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
        this.textureView = gpuDevice.createTextureView(this.texture);
    }

    @Override
    public GpuTextureView textureView() {
        return this.textureView;
    }

    @Override
    public GpuSampler sampler() {
        return this.sampler;
    }

    public GpuTexture getTexture() {
        return this.texture;
    }

    // uploads just the given sub-rectangle instead of the whole atlas, since only a few
    // node-sized regions actually change per frame outside of a real simulation tick
    public void uploadRegion(NativeImage region, int x, int y) {
        if (this.texture != null) {
            region.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), this.texture, 0, 0, x, y);
        } else {
            WakesClient.LOGGER.warn("Trying to upload disposed wake atlas texture");
        }
    }

    // uploads the top `rows` rows (full width) of `source` directly from its own backing buffer,
    // with no copy: a row-major image's top rows are already a contiguous prefix of its memory,
    // so this is just a bounded view into the same bytes the full-atlas upload would already send
    public void uploadTopRows(NativeImage source, int rows) {
        if (this.texture != null) {
            ByteBuffer buf = source.getPixelBytes();
            buf.rewind();
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(this.texture, buf, 0, 0, 0, 0, source.getWidth(), rows);
        } else {
            WakesClient.LOGGER.warn("Trying to upload disposed wake atlas texture");
        }
    }

    @Override
    public void close() {
        this.pixels.close();
        if (this.textureView != null) {
            this.textureView.close();
            this.textureView = null;
        }
        if (this.texture != null) {
            this.texture.close();
            this.texture = null;
        }
    }
}
