package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.nature.DesertMouse;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** The mouse from the sketch in docs/concepts/survival.html: three whiskers on its left, two on its right. */
final class DesertMouseModel extends HierarchicalModel<DesertMouse> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Arrakis.id("desert_mouse"), "main");
    private static final int TAIL_PARTS = 5;
    /** How high it bounds, in pixels. */
    private static final float BOUND = 5;

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightEar;
    private final ModelPart leftEar;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final List<ModelPart> tail = new ArrayList<>();

    DesertMouseModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        rightEar = head.getChild("right_ear");
        leftEar = head.getChild("left_ear");
        rightLeg = body.getChild("right_leg");
        leftLeg = body.getChild("left_leg");
        ModelPart part = body;
        for (int i = 0; i < TAIL_PARTS; i++) {
            part = part.getChild("tail" + i);
            tail.add(part);
        }
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(DesertMouse mouse, float stride, float strideLength, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float pace = Math.min(1, strideLength * 1.6F);
        float swing = stride * 0.55F;
        float hop = Math.abs(Mth.sin(swing)) * pace;
        body.y -= hop * BOUND;
        // Nose up as it leaves the ground, down as it lands.
        body.xRot -= Mth.sin(swing * 2) * 0.3F * pace;
        head.yRot += headYaw * Mth.DEG_TO_RAD * 0.7F;
        head.xRot += headPitch * Mth.DEG_TO_RAD * 0.7F + Mth.sin(age * 0.45F) * 0.03F * (1 - pace);
        rightLeg.xRot += hop * 0.9F;
        leftLeg.xRot += hop * 0.9F;
        float twitch = Mth.sin(age * 0.05F) > 0.9F ? Mth.sin(age * 1.1F) * 0.08F : 0;
        rightEar.xRot -= hop * 0.6F;
        leftEar.xRot -= hop * 0.6F - twitch;
        for (int i = 0; i < TAIL_PARTS; i++) {
            tail.get(i).xRot += Mth.sin(age * 0.15F - i * 0.5F) * 0.06F - hop * 0.12F;
        }
    }

    static LayerDefinition create() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2, -6, -2, 4, 4, 5, new CubeDeformation(0, 0, 0))
                        .texOffs(18, 0).addBox(-2.5F, -5.6F, 0.7F, 5, 4, 3, new CubeDeformation(-0.2F, -0.2F, 0))
                        .texOffs(50, 9).addBox(-1.7F, -3.4F, -2.7F, 1, 2, 1, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                        .texOffs(58, 9).addBox(0.7F, -3.4F, -2.7F, 1, 2, 1, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(0, 24, 0, 0, 0, 0));
        var head = body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(34, 0).addBox(-2, -2.1F, -2.8F, 4, 3, 4, new CubeDeformation(-0.2F, 0.1F, -0.2F))
                        .texOffs(34, 9).addBox(-1, -1, -4.2F, 2, 2, 2, new CubeDeformation(-0.1F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(0, -6, -2.4F, 0, 0, 0));
        head.addOrReplaceChild("whisker0", CubeListBuilder.create()
                        .texOffs(28, 15).addBox(-0.25F, -0.5F, -0.5F, 2, 1, 1, new CubeDeformation(-0.25F, -0.43F, -0.43F)),
                PartPose.offsetAndRotation(0.85F, -0.448F, -3.4F, 0, 0.25F, -0.16F));
        head.addOrReplaceChild("whisker1", CubeListBuilder.create()
                        .texOffs(28, 15).addBox(-0.25F, -0.5F, -0.5F, 2, 1, 1, new CubeDeformation(-0.25F, -0.43F, -0.43F)),
                PartPose.offsetAndRotation(0.85F, 0, -3.4F, 0, 0.25F, 0));
        head.addOrReplaceChild("whisker2", CubeListBuilder.create()
                        .texOffs(28, 15).addBox(-0.25F, -0.5F, -0.5F, 2, 1, 1, new CubeDeformation(-0.25F, -0.43F, -0.43F)),
                PartPose.offsetAndRotation(0.85F, 0.448F, -3.4F, 0, 0.25F, 0.16F));
        head.addOrReplaceChild("whisker3", CubeListBuilder.create()
                        .texOffs(28, 15).addBox(-1.75F, -0.5F, -0.5F, 2, 1, 1, new CubeDeformation(-0.25F, -0.43F, -0.43F)),
                PartPose.offsetAndRotation(-0.85F, -0.224F, -3.4F, 0, -0.25F, 0.08F));
        head.addOrReplaceChild("whisker4", CubeListBuilder.create()
                        .texOffs(28, 15).addBox(-1.75F, -0.5F, -0.5F, 2, 1, 1, new CubeDeformation(-0.25F, -0.43F, -0.43F)),
                PartPose.offsetAndRotation(-0.85F, 0.224F, -3.4F, 0, -0.25F, -0.08F));
        head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                        .texOffs(58, 0).addBox(-1, -4.2F, -0.5F, 2, 4, 1, new CubeDeformation(0, 0.2F, -0.2F)),
                PartPose.offsetAndRotation(-1.3F, -2, -0.2F, -0.12F, 0, -0.28F));
        head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                        .texOffs(8, 9).addBox(-1, -4.2F, -0.5F, 2, 4, 1, new CubeDeformation(0, 0.2F, -0.2F)),
                PartPose.offsetAndRotation(1.3F, -2, -0.2F, -0.12F, 0, 0.28F));
        body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                        .texOffs(50, 0).addBox(-0.5F, -0.9F, -1.5F, 1, 3, 3, new CubeDeformation(0.2F, 0, -0.2F))
                        .texOffs(54, 9).addBox(-0.6F, 1.4F, 0.2F, 1, 2, 1, new CubeDeformation(-0.05F, -0.2F, -0.05F))
                        .texOffs(14, 9).addBox(-0.6F, 2.75F, -3, 1, 1, 4, new CubeDeformation(0.05F, -0.15F, 0.1F)),
                PartPose.offsetAndRotation(-2.1F, -3.6F, 1.8F, 0, 0, 0));
        body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                        .texOffs(0, 9).addBox(-0.5F, -0.9F, -1.5F, 1, 3, 3, new CubeDeformation(0.2F, 0, -0.2F))
                        .texOffs(0, 15).addBox(-0.4F, 1.4F, 0.2F, 1, 2, 1, new CubeDeformation(-0.05F, -0.2F, -0.05F))
                        .texOffs(24, 9).addBox(-0.4F, 2.75F, -3, 1, 1, 4, new CubeDeformation(0.05F, -0.15F, 0.1F)),
                PartPose.offsetAndRotation(2.1F, -3.6F, 1.8F, 0, 0, 0));
        var tail0 = body.addOrReplaceChild("tail0", CubeListBuilder.create()
                        .texOffs(4, 15).addBox(-0.5F, -0.5F, 0.2F, 1, 1, 2, new CubeDeformation(-0.15F, -0.15F, 0.2F)),
                PartPose.offsetAndRotation(0, -3.4F, 3.6F, 0.1F, 0, 0));
        var tail1 = tail0.addOrReplaceChild("tail1", CubeListBuilder.create()
                        .texOffs(10, 15).addBox(-0.5F, -0.5F, 0.2F, 1, 1, 2, new CubeDeformation(-0.15F, -0.15F, 0.2F)),
                PartPose.offsetAndRotation(0, 0, 2.3F, 0.271F, 0, 0));
        var tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
                        .texOffs(16, 15).addBox(-0.5F, -0.5F, 0.2F, 1, 1, 2, new CubeDeformation(-0.15F, -0.15F, 0.2F)),
                PartPose.offsetAndRotation(0, 0, 2.3F, 0.25F, 0, 0));
        var tail3 = tail2.addOrReplaceChild("tail3", CubeListBuilder.create()
                        .texOffs(22, 15).addBox(-0.5F, -0.5F, 0.2F, 1, 1, 2, new CubeDeformation(-0.15F, -0.15F, 0.2F)),
                PartPose.offsetAndRotation(0, 0, 2.3F, 0.24F, 0, 0));
        tail3.addOrReplaceChild("tail4", CubeListBuilder.create()
                        .texOffs(42, 9).addBox(-1, -1, 0.2F, 2, 2, 2, new CubeDeformation(-0.2F, -0.2F, 0.2F)),
                PartPose.offsetAndRotation(0, 0, 2.3F, 0.245F, 0, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }
}
