package io.github.tdwolff.arrakis.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.LinkedHashMap;
import java.util.Map;

/** The shapes of the suits, taken from the sketch in docs/concepts/stillsuit.html. */
final class StillsuitShapes {
    private static final int TEXTURE_WIDTH = 128;
    private static final int TEXTURE_HEIGHT = 64;

    private StillsuitShapes() {}

    static LayerDefinition patchwork(EquipmentSlot slot) {
        var suit = new SuitBuilder();
        switch (slot) {
            case HEAD -> {
                suit.box("head", 0, 17, 0, -2.2F, 0.1F, 9.2F, 1.2F, 9.2F, 9, 1, 9);
                suit.box("head", 98, 0, 0, -8.4F, 0.1F, 1.4F, 0.7F, 9.2F, 1, 1, 9);
                suit.box("head", 118, 0, 0, -5.4F, 4.5F, 1.4F, 6.4F, 0.7F, 1, 6, 1);
                suit.box("head", 54, 27, -4.7F, -2.2F, 0.4F, 0.6F, 1.8F, 1.8F, 1, 2, 2);
                suit.box("head", 54, 27, 4.7F, -2.2F, 0.4F, 0.6F, 1.8F, 1.8F, 1, 2, 2);
                suit.box("head", 60, 27, 0, -1.4F, -4.1F, 9.2F, 3.2F, 1.4F, 9, 3, 1);
                suit.box("head", 90, 27, 0, -2.9F, -4.7F, 2, 1.6F, 1.2F, 2, 2, 1);
                suit.box("head", 96, 27, 3, -1.1F, -4.9F, 1.6F, 1.6F, 1.2F, 2, 2, 1);
                suit.box("head", 122, 0, 3.4F, 1.6F, -3.2F, 1, 5.4F, 1, 1, 5, 1);
            }
            case CHEST -> {
                suit.box("body", 0, 0, 0, 6, 0, 9, 12.4F, 5, 9, 12, 5);
                suit.box("body", 68, 0, 0, 3.1F, 0, 9.4F, 6, 5.6F, 9, 6, 6);
                suit.box("body", 22, 27, -1.6F, 8.2F, -3, 4.4F, 3.6F, 1.6F, 4, 4, 2);
                suit.box("body", 122, 17, 3.4F, 6.1F, -3.3F, 1, 4.4F, 1, 1, 4, 1);
                suit.box("body", 102, 27, 1.75F, 7.8F, -3.3F, 2.3F, 1, 1, 2, 1, 1);
                suit.box("body", 76, 17, 0, 11.4F, 0, 9.4F, 1.6F, 5.4F, 9, 2, 5);
                suit.box("body", 104, 17, 1.4F, 4, 3.4F, 3.4F, 5, 2, 3, 5, 2);
                suit.box("right_arm", 28, 0, -1, 4, 0, 4.6F, 12.2F, 4.6F, 5, 12, 5);
                suit.box("right_arm", 34, 27, -1, 6.6F, 0, 4.9F, 1, 4.9F, 5, 1, 5);
                suit.box("left_arm", 28, 0, 1, 4, 0, 4.6F, 12.2F, 4.6F, 5, 12, 5);
                suit.box("left_arm", 36, 17, 1, -0.6F, 0, 5.2F, 3.6F, 5.2F, 5, 4, 5);
                suit.box("left_arm", 34, 27, 1, 6.6F, 0, 4.9F, 1, 4.9F, 5, 1, 5);
            }
            case LEGS -> {
                suit.box("right_leg", 48, 0, -0.1F, 4.6F, 0, 4.6F, 9, 4.6F, 5, 9, 5);
                suit.box("right_leg", 80, 27, -0.1F, 5.8F, -2.4F, 3.8F, 3, 1, 4, 3, 1);
                suit.box("right_leg", 114, 17, -2.6F, 2.8F, 0, 1, 4, 3, 1, 4, 3);
                suit.box("left_leg", 48, 0, 0.1F, 4.6F, 0, 4.6F, 9, 4.6F, 5, 9, 5);
                suit.box("left_leg", 114, 17, 2.6F, 2.8F, 0, 1, 4, 3, 1, 4, 3);
            }
            case FEET -> {
                suit.box("right_leg", 56, 17, -0.1F, 10.1F, 0, 5, 4, 5, 5, 4, 5);
                suit.box("right_leg", 34, 27, -0.1F, 8.3F, 0, 5.2F, 1, 5.2F, 5, 1, 5);
                suit.box("right_leg", 0, 27, -0.1F, 11.5F, -0.4F, 5.2F, 1.2F, 6, 5, 1, 6);
                suit.box("left_leg", 56, 17, 0.1F, 10.1F, 0, 5, 4, 5, 5, 4, 5);
                suit.box("left_leg", 34, 27, 0.1F, 8.3F, 0, 5.2F, 1, 5.2F, 5, 1, 5);
                suit.box("left_leg", 0, 27, 0.1F, 11.5F, -0.4F, 5.2F, 1.2F, 6, 5, 1, 6);
            }
            default -> throw new IllegalArgumentException("no suit goes on " + slot);
        }
        return suit.build();
    }

    static LayerDefinition stillsuit(EquipmentSlot slot) {
        var suit = new SuitBuilder();
        switch (slot) {
            case HEAD -> {
                suit.box("head", 0, 17, 0, -7.6F, 0, 9.4F, 2.4F, 9.4F, 9, 2, 9);
                suit.box("head", 72, 17, 0, -3.2F, 3.8F, 9.4F, 7.2F, 2, 9, 7, 2);
                suit.box("head", 48, 0, -4.2F, -3.2F, 0.8F, 1.2F, 7.2F, 7.6F, 1, 7, 8);
                suit.box("head", 48, 0, 4.2F, -3.2F, 0.8F, 1.2F, 7.2F, 7.6F, 1, 7, 8);
                suit.box("head", 36, 17, 0, 0.1F, 0, 9.2F, 1.6F, 9.2F, 9, 2, 9);
                suit.box("head", 106, 28, 0, -1.4F, -4.1F, 9.2F, 3.2F, 1.4F, 9, 3, 1);
                suit.box("head", 10, 37, 0, -2.9F, -4.7F, 2, 1.6F, 1.2F, 2, 2, 1);
                suit.box("head", 16, 37, -3, -1.1F, -4.9F, 1.6F, 1.6F, 1.2F, 2, 2, 1);
                suit.box("head", 16, 37, 3, -1.1F, -4.9F, 1.6F, 1.6F, 1.2F, 2, 2, 1);
                suit.box("head", 124, 0, 3.4F, 1.6F, -3.2F, 1, 5.4F, 1, 1, 5, 1);
            }
            case CHEST -> {
                suit.box("body", 0, 0, 0, 6, 0, 9, 12.4F, 5, 9, 12, 5);
                suit.box("body", 86, 0, 0, 3.1F, 0, 9.4F, 6, 5.6F, 9, 6, 6);
                suit.box("body", 70, 28, -1.6F, 8.2F, -3, 4.4F, 3.6F, 1.6F, 4, 4, 2);
                suit.box("body", 102, 28, 3.4F, 6.1F, -3.3F, 1, 4.4F, 1, 1, 4, 1);
                suit.box("body", 22, 37, 1.75F, 7.8F, -3.3F, 2.3F, 1, 1, 2, 1, 1);
                suit.box("body", 20, 28, 0, 11.4F, 0, 9.4F, 1.6F, 5.4F, 9, 2, 5);
                suit.box("body", 114, 17, 0, 3.6F, 3.4F, 5, 6, 1.6F, 5, 6, 2);
                suit.box("right_arm", 28, 0, -1, 4, 0, 4.6F, 12.2F, 4.6F, 5, 12, 5);
                suit.box("right_arm", 94, 17, -1, -0.6F, 0, 5.2F, 3.6F, 5.2F, 5, 4, 5);
                suit.box("right_arm", 82, 28, -1, 6.6F, 0, 4.9F, 1, 4.9F, 5, 1, 5);
                suit.box("left_arm", 28, 0, 1, 4, 0, 4.6F, 12.2F, 4.6F, 5, 12, 5);
                suit.box("left_arm", 94, 17, 1, -0.6F, 0, 5.2F, 3.6F, 5.2F, 5, 4, 5);
                suit.box("left_arm", 82, 28, 1, 6.6F, 0, 4.9F, 1, 4.9F, 5, 1, 5);
            }
            case LEGS -> {
                suit.box("right_leg", 66, 0, -0.1F, 4.6F, 0, 4.6F, 9, 4.6F, 5, 9, 5);
                suit.box("right_leg", 0, 37, -0.1F, 5.8F, -2.4F, 3.8F, 3, 1, 4, 3, 1);
                suit.box("right_leg", 116, 0, -2.6F, 2.8F, 0, 1, 4, 3, 1, 4, 3);
                suit.box("left_leg", 66, 0, 0.1F, 4.6F, 0, 4.6F, 9, 4.6F, 5, 9, 5);
                suit.box("left_leg", 0, 37, 0.1F, 5.8F, -2.4F, 3.8F, 3, 1, 4, 3, 1);
                suit.box("left_leg", 116, 0, 2.6F, 2.8F, 0, 1, 4, 3, 1, 4, 3);
            }
            case FEET -> {
                suit.box("right_leg", 0, 28, -0.1F, 10.1F, 0, 5, 4, 5, 5, 4, 5);
                suit.box("right_leg", 82, 28, -0.1F, 8.3F, 0, 5.2F, 1, 5.2F, 5, 1, 5);
                suit.box("right_leg", 48, 28, -0.1F, 11.5F, -0.4F, 5.2F, 1.2F, 6, 5, 1, 6);
                suit.box("left_leg", 0, 28, 0.1F, 10.1F, 0, 5, 4, 5, 5, 4, 5);
                suit.box("left_leg", 82, 28, 0.1F, 8.3F, 0, 5.2F, 1, 5.2F, 5, 1, 5);
                suit.box("left_leg", 48, 28, 0.1F, 11.5F, -0.4F, 5.2F, 1.2F, 6, 5, 1, 6);
            }
            default -> throw new IllegalArgumentException("no suit goes on " + slot);
        }
        return suit.build();
    }
    /** Gathers the boxes for each part of the body. Parts without any stay empty. */
    private static final class SuitBuilder {
        private static final Map<String, PartPose> PARTS = Map.of("head", PartPose.ZERO, "hat", PartPose.ZERO, "body", PartPose.ZERO,
                "right_arm", PartPose.offset(-5, 2, 0), "left_arm", PartPose.offset(5, 2, 0),
                "right_leg", PartPose.offset(-1.9F, 12, 0), "left_leg", PartPose.offset(1.9F, 12, 0));

        private final Map<String, CubeListBuilder> cubes = new LinkedHashMap<>();

        SuitBuilder() {
            PARTS.keySet().forEach(part -> cubes.put(part, CubeListBuilder.create()));
        }

        /** Adds a box by its middle and exact size. The last three numbers are its size on the texture, in whole pixels. */
        void box(String part, int u, int v, float x, float y, float z, float width, float height, float depth, int across, int down, int deep) {
            cubes.get(part).texOffs(u, v).addBox(x - across / 2F, y - down / 2F, z - deep / 2F, across, down, deep,
                    new CubeDeformation((width - across) / 2, (height - down) / 2, (depth - deep) / 2));
        }

        LayerDefinition build() {
            var mesh = new MeshDefinition();
            cubes.forEach((part, boxes) -> mesh.getRoot().addOrReplaceChild(part, boxes, PARTS.get(part)));
            return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
    }
}
