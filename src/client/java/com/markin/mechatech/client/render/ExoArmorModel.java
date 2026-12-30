package com.markin.mechatech.client.render;

import com.markin.mechatech.MechaTech;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Modelo 3D da exo-armadura, estilo "mecha musume": blindagem pesada nos membros,
 * peitoral, chifre e aletas no capacete, asas/propulsores nas costas, saiote e
 * botas grandes — deixando braços, barriga e coxas à mostra (aparece a skin).
 * Cada slot usa uma cópia do modelo mostrando só as peças daquele slot.
 * (Gerado a partir do script de modelagem — as coordenadas batem com a textura.)
 */
public class ExoArmorModel extends HumanoidModel<HumanoidRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MechaTech.id("exo_armor"), "main");

	public ExoArmorModel(ModelPart root, EquipmentSlot slot) {
		super(root);
		this.head.getChild("helm").visible = slot == EquipmentSlot.HEAD;
		this.hat.visible = false;
		this.body.getChild("chest").visible = slot == EquipmentSlot.CHEST;
		this.body.getChild("waist").visible = slot == EquipmentSlot.LEGS;
		this.rightArm.getChild("arm").visible = slot == EquipmentSlot.CHEST;
		this.leftArm.getChild("arm").visible = slot == EquipmentSlot.CHEST;
		this.rightLeg.getChild("thigh").visible = slot == EquipmentSlot.LEGS;
		this.leftLeg.getChild("thigh").visible = slot == EquipmentSlot.LEGS;
		this.rightLeg.getChild("boot").visible = slot == EquipmentSlot.FEET;
		this.leftLeg.getChild("boot").visible = slot == EquipmentSlot.FEET;
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
		PartDefinition rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
		PartDefinition leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
		PartDefinition rightLeg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
		PartDefinition leftLeg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));

		PartDefinition headHelm = head.addOrReplaceChild("helm", CubeListBuilder.create()
			.texOffs(21, 0).addBox(-1.25F, -9.25F, -4.75F, 2.5F, 0.75F, 9.5F)
			.texOffs(125, 0).addBox(-0.5F, -9.75F, -4.25F, 1.0F, 0.5F, 7.75F)
			.texOffs(159, 25).addBox(-4.75F, -7.75F, 4.6F, 9.5F, 2.25F, 0.5F)
			.texOffs(220, 19).addBox(-2.0F, -7.25F, 5.1F, 4.0F, 3.25F, 0.75F)
			.texOffs(225, 29).addBox(-1.0F, -6.75F, 5.85F, 2.0F, 1.0F, 0.25F)
			.texOffs(168, 29).addBox(-4.9F, -7.5F, -5.0F, 9.75F, 1.0F, 0.5F)
			.texOffs(0, 0).addBox(-5.1F, -7.75F, -4.9F, 0.5F, 1.75F, 10.0F)
			.texOffs(63, 29).addBox(-4.6F, -8.5F, -4.9F, 3.25F, 0.5F, 1.5F)
			.texOffs(178, 0).addBox(-5.25F, -6.9F, -3.6F, 0.25F, 0.25F, 7.25F).mirror(true)
			.texOffs(0, 0).addBox(4.6F, -7.75F, -4.9F, 0.5F, 1.75F, 10.0F)
			.texOffs(63, 29).addBox(1.35F, -8.5F, -4.9F, 3.25F, 0.5F, 1.5F)
			.texOffs(178, 0).addBox(5.0F, -6.9F, -3.6F, 0.25F, 0.25F, 7.25F), PartPose.ZERO);
		headHelm.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(179, 25).addBox(-1.0F, -1.0F, -0.5F, 2.0F, 2.0F, 0.75F)
			.texOffs(100, 29).addBox(-0.6F, -0.6F, -0.9F, 1.25F, 1.25F, 0.5F), PartPose.offsetAndRotation(0.0F, -7.3F, -5.3F, 0.0F, 0.0F, 0.7854F));
		headHelm.addOrReplaceChild("p1", CubeListBuilder.create()
			.texOffs(0, 29).addBox(-4.75F, -1.75F, -0.6F, 4.75F, 1.75F, 0.5F)
			.texOffs(0, 32).addBox(-4.25F, 0.0F, -0.4F, 3.5F, 0.5F, 0.5F), PartPose.offsetAndRotation(-0.2F, -6.1F, -5.1F, 0.0F, 0.2269F, 0.2443F));
		PartDefinition n3 = headHelm.addOrReplaceChild("p2", CubeListBuilder.create()
			.texOffs(120, 19).addBox(-0.75F, -3.75F, -0.4F, 1.5F, 4.25F, 0.75F), PartPose.offsetAndRotation(-1.1F, -7.6F, -5.2F, -0.2443F, 0.0F, -0.6981F));
		n3.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(44, 25).addBox(-0.5F, -3.25F, -0.25F, 1.0F, 3.25F, 0.5F)
			.texOffs(104, 29).addBox(-0.25F, -4.75F, -0.12F, 0.5F, 1.5F, 0.25F), PartPose.offsetAndRotation(0.0F, -3.6F, 0.0F, -0.1396F, 0.0F, -0.1745F));
		headHelm.addOrReplaceChild("p3", CubeListBuilder.create()
			.texOffs(76, 25).addBox(-0.5F, -2.75F, -0.3F, 1.0F, 3.0F, 0.5F), PartPose.offsetAndRotation(-2.7F, -7.0F, -5.2F, -0.2443F, 0.0F, -1.1519F));
		PartDefinition n6 = headHelm.addOrReplaceChild("p4", CubeListBuilder.create()
			.texOffs(246, 0).addBox(-0.75F, -1.6F, -1.6F, 1.5F, 3.25F, 3.25F), PartPose.offsetAndRotation(-5.35F, -4.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		n6.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(0, 12).addBox(-0.6F, -1.6F, -1.6F, 1.25F, 3.25F, 3.25F)
			.texOffs(230, 19).addBox(-1.1F, -1.0F, -1.0F, 0.5F, 2.0F, 2.0F)
			.texOffs(73, 29).addBox(-1.35F, -0.5F, -0.5F, 0.25F, 1.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));
		PartDefinition n8 = n6.addOrReplaceChild("p1", CubeListBuilder.create()
			.texOffs(166, 0).addBox(-0.3F, -1.5F, 0.0F, 0.5F, 2.25F, 5.5F), PartPose.offsetAndRotation(-0.6F, -0.8F, 0.8F, 0.4189F, -0.3491F, 0.0F));
		n8.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(125, 19).addBox(-0.2F, -1.0F, 0.0F, 0.5F, 1.5F, 3.5F)
			.texOffs(11, 29).addBox(-0.12F, -0.75F, 3.5F, 0.25F, 1.0F, 1.25F), PartPose.offsetAndRotation(0.0F, -0.4F, 5.3F, 0.1571F, -0.0873F, 0.0F));
		n6.addOrReplaceChild("p2", CubeListBuilder.create()
			.texOffs(30, 19).addBox(-0.2F, -0.75F, 0.0F, 0.5F, 1.25F, 4.25F)
			.texOffs(106, 29).addBox(-0.12F, -0.5F, 4.25F, 0.25F, 0.75F, 1.0F), PartPose.offsetAndRotation(-0.5F, 0.8F, 0.8F, -0.1745F, -0.4189F, 0.0F));
		headHelm.addOrReplaceChild("p5", CubeListBuilder.create()
			.texOffs(174, 12).addBox(-0.5F, -0.75F, -3.5F, 0.5F, 2.25F, 3.75F)
			.texOffs(109, 29).addBox(-0.4F, 0.5F, -4.4F, 0.25F, 0.75F, 1.0F), PartPose.offsetAndRotation(-4.75F, -2.6F, -1.0F, 0.1047F, 0.1047F, 0.0F));
		headHelm.addOrReplaceChild("p6", CubeListBuilder.create().mirror(true)
			.texOffs(0, 29).addBox(0.0F, -1.75F, -0.6F, 4.75F, 1.75F, 0.5F)
			.texOffs(0, 32).addBox(0.75F, 0.0F, -0.4F, 3.5F, 0.5F, 0.5F), PartPose.offsetAndRotation(0.2F, -6.1F, -5.1F, 0.0F, -0.2269F, -0.2443F));
		PartDefinition n13 = headHelm.addOrReplaceChild("p7", CubeListBuilder.create().mirror(true)
			.texOffs(120, 19).addBox(-0.75F, -3.75F, -0.4F, 1.5F, 4.25F, 0.75F), PartPose.offsetAndRotation(1.1F, -7.6F, -5.2F, -0.2443F, 0.0F, 0.6981F));
		n13.addOrReplaceChild("p0", CubeListBuilder.create().mirror(true)
			.texOffs(44, 25).addBox(-0.5F, -3.25F, -0.25F, 1.0F, 3.25F, 0.5F)
			.texOffs(104, 29).addBox(-0.25F, -4.75F, -0.12F, 0.5F, 1.5F, 0.25F), PartPose.offsetAndRotation(0.0F, -3.6F, 0.0F, -0.1396F, 0.0F, 0.1745F));
		headHelm.addOrReplaceChild("p8", CubeListBuilder.create().mirror(true)
			.texOffs(76, 25).addBox(-0.5F, -2.75F, -0.3F, 1.0F, 3.0F, 0.5F), PartPose.offsetAndRotation(2.7F, -7.0F, -5.2F, -0.2443F, 0.0F, 1.1519F));
		PartDefinition n16 = headHelm.addOrReplaceChild("p9", CubeListBuilder.create().mirror(true)
			.texOffs(246, 0).addBox(-0.75F, -1.6F, -1.6F, 1.5F, 3.25F, 3.25F), PartPose.offsetAndRotation(5.35F, -4.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		n16.addOrReplaceChild("p0", CubeListBuilder.create().mirror(true)
			.texOffs(0, 12).addBox(-0.65F, -1.6F, -1.6F, 1.25F, 3.25F, 3.25F)
			.texOffs(230, 19).addBox(0.6F, -1.0F, -1.0F, 0.5F, 2.0F, 2.0F)
			.texOffs(73, 29).addBox(1.1F, -0.5F, -0.5F, 0.25F, 1.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));
		PartDefinition n18 = n16.addOrReplaceChild("p1", CubeListBuilder.create().mirror(true)
			.texOffs(166, 0).addBox(-0.2F, -1.5F, 0.0F, 0.5F, 2.25F, 5.5F), PartPose.offsetAndRotation(0.6F, -0.8F, 0.8F, 0.4189F, 0.3491F, 0.0F));
		n18.addOrReplaceChild("p0", CubeListBuilder.create().mirror(true)
			.texOffs(125, 19).addBox(-0.3F, -1.0F, 0.0F, 0.5F, 1.5F, 3.5F)
			.texOffs(11, 29).addBox(-0.13F, -0.75F, 3.5F, 0.25F, 1.0F, 1.25F), PartPose.offsetAndRotation(0.0F, -0.4F, 5.3F, 0.1571F, 0.0873F, 0.0F));
		n16.addOrReplaceChild("p2", CubeListBuilder.create().mirror(true)
			.texOffs(30, 19).addBox(-0.3F, -0.75F, 0.0F, 0.5F, 1.25F, 4.25F)
			.texOffs(106, 29).addBox(-0.13F, -0.5F, 4.25F, 0.25F, 0.75F, 1.0F), PartPose.offsetAndRotation(0.5F, 0.8F, 0.8F, -0.1745F, 0.4189F, 0.0F));
		headHelm.addOrReplaceChild("p10", CubeListBuilder.create().mirror(true)
			.texOffs(174, 12).addBox(0.0F, -0.75F, -3.5F, 0.5F, 2.25F, 3.75F)
			.texOffs(109, 29).addBox(0.15F, 0.5F, -4.4F, 0.25F, 0.75F, 1.0F), PartPose.offsetAndRotation(4.75F, -2.6F, -1.0F, 0.1047F, -0.1047F, 0.0F));
		PartDefinition bodyChest = body.addOrReplaceChild("chest", CubeListBuilder.create()
			.texOffs(112, 29).addBox(-3.0F, -0.75F, -2.9F, 6.0F, 1.25F, 0.5F)
			.texOffs(125, 29).addBox(-3.0F, -0.75F, 2.35F, 6.0F, 1.25F, 0.5F)
			.texOffs(40, 19).addBox(-4.35F, 0.1F, -2.75F, 8.75F, 5.0F, 0.5F)
			.texOffs(76, 12).addBox(-4.35F, 0.1F, 2.35F, 8.75F, 5.75F, 0.5F)
			.texOffs(235, 19).addBox(-1.25F, 0.9F, -4.25F, 2.5F, 2.75F, 1.25F)
			.texOffs(193, 0).addBox(-2.5F, 0.25F, 2.9F, 5.0F, 5.75F, 1.75F)
			.texOffs(9, 12).addBox(-1.75F, -0.25F, 3.2F, 3.5F, 4.25F, 2.25F)
			.texOffs(185, 25).addBox(-0.5F, 0.75F, 5.5F, 1.0F, 2.5F, 0.25F)
			.texOffs(189, 29).addBox(-1.0F, 6.1F, 2.3F, 2.0F, 0.75F, 0.75F)
			.texOffs(195, 29).addBox(-0.9F, 7.1F, 2.3F, 1.75F, 0.75F, 0.75F)
			.texOffs(230, 29).addBox(-0.8F, 8.1F, 2.3F, 1.5F, 0.75F, 0.5F)
			.texOffs(8, 32).addBox(-0.7F, 9.1F, 2.3F, 1.5F, 0.75F, 0.25F)
			.texOffs(21, 12).addBox(-4.25F, -0.5F, -2.9F, 2.0F, 0.75F, 5.75F).mirror(true)
			.texOffs(21, 12).addBox(2.25F, -0.5F, -2.9F, 2.0F, 0.75F, 5.75F), PartPose.ZERO);
		bodyChest.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(188, 25).addBox(-1.0F, -1.0F, -0.35F, 2.0F, 2.0F, 0.75F)
			.texOffs(138, 29).addBox(-0.6F, -0.6F, -0.6F, 1.25F, 1.25F, 0.5F), PartPose.offsetAndRotation(0.0F, 2.3F, -4.3F, 0.0F, 0.0F, 0.7854F));
		bodyChest.addOrReplaceChild("p1", CubeListBuilder.create()
			.texOffs(194, 25).addBox(-1.1F, 0.0F, -0.9F, 2.25F, 1.75F, 1.0F)
			.texOffs(14, 29).addBox(-0.75F, 1.75F, -0.7F, 1.5F, 1.5F, 0.75F)
			.texOffs(200, 29).addBox(-0.4F, 3.25F, -0.5F, 0.75F, 1.0F, 0.5F), PartPose.offsetAndRotation(0.0F, 3.7F, -3.0F, 0.0873F, 0.0F, 0.0F));
		bodyChest.addOrReplaceChild("p2", CubeListBuilder.create()
			.texOffs(170, 19).addBox(-3.4F, -1.25F, -1.0F, 3.5F, 3.0F, 1.25F)
			.texOffs(76, 29).addBox(-3.0F, 1.75F, -0.8F, 3.0F, 1.0F, 1.0F)
			.texOffs(42, 32).addBox(-2.6F, 2.05F, -0.95F, 1.5F, 0.25F, 0.25F)
			.texOffs(30, 32).addBox(-2.75F, -0.6F, -1.2F, 1.5F, 0.5F, 0.25F), PartPose.offsetAndRotation(-0.9F, 1.4F, -2.9F, -0.1571F, 0.2967F, 0.0524F));
		bodyChest.addOrReplaceChild("p3", CubeListBuilder.create()
			.texOffs(183, 12).addBox(-0.5F, 0.0F, -2.6F, 0.5F, 1.0F, 5.0F)
			.texOffs(234, 29).addBox(-0.4F, 0.0F, -2.9F, 2.0F, 0.75F, 0.5F), PartPose.offsetAndRotation(-4.15F, 3.0F, 0.0F, 0.0F, 0.0F, -0.1047F));
		bodyChest.addOrReplaceChild("p4", CubeListBuilder.create()
			.texOffs(194, 12).addBox(-0.5F, 0.0F, -2.45F, 0.5F, 1.0F, 5.0F)
			.texOffs(239, 29).addBox(-0.4F, 0.0F, -2.9F, 1.5F, 0.75F, 0.5F), PartPose.offsetAndRotation(-4.15F, 4.15F, 0.0F, 0.0F, 0.0F, -0.0349F));
		bodyChest.addOrReplaceChild("p5", CubeListBuilder.create()
			.texOffs(0, 19).addBox(-0.5F, 0.0F, -2.3F, 0.5F, 1.0F, 4.75F)
			.texOffs(243, 29).addBox(-0.4F, 0.0F, -2.9F, 1.0F, 0.75F, 0.5F), PartPose.offsetAndRotation(-4.15F, 5.3F, 0.0F, 0.0F, 0.0F, 0.0349F));
		bodyChest.addOrReplaceChild("p6", CubeListBuilder.create()
			.texOffs(110, 25).addBox(-0.9F, 0.0F, -0.9F, 1.75F, 1.5F, 1.75F)
			.texOffs(180, 19).addBox(-1.25F, 1.5F, -1.25F, 2.5F, 1.75F, 2.5F)
			.texOffs(84, 29).addBox(-0.9F, 3.2F, -0.9F, 1.75F, 0.25F, 1.75F), PartPose.offsetAndRotation(-1.45F, 5.5F, 4.1F, 0.2793F, 0.0F, 0.1222F));
		PartDefinition n29 = bodyChest.addOrReplaceChild("p7", CubeListBuilder.create()
			.texOffs(220, 25).addBox(-3.0F, -0.6F, -0.6F, 3.0F, 1.25F, 1.25F), PartPose.offsetAndRotation(-2.3F, 1.6F, 4.0F, 0.0F, 0.4887F, 0.1396F));
		PartDefinition n30 = n29.addOrReplaceChild("p0", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.0F, 0.0F, 0.0F, 0.0F, -0.1745F, 0.0F));
		n30.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(190, 19).addBox(-1.1F, -1.1F, -1.0F, 2.25F, 2.25F, 2.0F)
			.texOffs(47, 25).addBox(-0.6F, -0.6F, -1.25F, 1.25F, 1.25F, 2.5F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.7854F));
		n30.addOrReplaceChild("p1", CubeListBuilder.create()
			.texOffs(59, 19).addBox(-1.375F, -5.89F, -0.25F, 2.75F, 5.0F, 0.5F)
			.texOffs(199, 19).addBox(-1.625F, -5.225F, -0.38F, 0.5F, 3.5F, 0.75F)
			.texOffs(117, 25).addBox(0.15F, -4.75F, -0.38F, 0.25F, 2.5F, 0.75F)
			.texOffs(19, 29).addBox(-1.125F, -7.98F, -0.18F, 2.0F, 2.0F, 0.25F)
			.texOffs(229, 25).addBox(-1.125F, -7.98F, -0.3F, 0.25F, 2.0F, 0.5F)
			.texOffs(79, 25).addBox(-1.125F, -11.25F, -0.12F, 1.75F, 3.25F, 0.25F)
			.texOffs(24, 29).addBox(-0.5F, -1.5F, -0.4F, 1.0F, 1.5F, 0.75F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.9F, 0.0F, 0.0F, -0.384F));
		n30.addOrReplaceChild("p2", CubeListBuilder.create()
			.texOffs(205, 12).addBox(-1.375F, -6.51F, -0.25F, 2.75F, 5.5F, 0.5F)
			.texOffs(141, 19).addBox(-1.625F, -5.775F, -0.38F, 0.5F, 4.0F, 0.75F)
			.texOffs(55, 25).addBox(0.15F, -5.25F, -0.38F, 0.25F, 3.0F, 0.75F)
			.texOffs(231, 25).addBox(-1.125F, -8.82F, -0.18F, 2.0F, 2.25F, 0.25F)
			.texOffs(201, 25).addBox(-1.125F, -8.82F, -0.3F, 0.25F, 2.25F, 0.5F)
			.texOffs(57, 25).addBox(-1.125F, -12.25F, -0.12F, 1.75F, 3.5F, 0.25F)
			.texOffs(28, 29).addBox(-0.5F, -1.5F, -0.4F, 1.0F, 1.5F, 0.75F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.25F, 0.0F, 0.0F, -1.0123F));
		n30.addOrReplaceChild("p3", CubeListBuilder.create()
			.texOffs(144, 19).addBox(-1.25F, -5.27F, -0.25F, 2.5F, 4.25F, 0.5F)
			.texOffs(61, 25).addBox(-1.5F, -4.675F, -0.38F, 0.5F, 3.0F, 0.75F)
			.texOffs(203, 25).addBox(0.15F, -4.25F, -0.38F, 0.25F, 2.0F, 0.75F)
			.texOffs(91, 29).addBox(-1.0F, -7.14F, -0.18F, 1.75F, 1.75F, 0.25F)
			.texOffs(32, 29).addBox(-1.0F, -7.14F, -0.3F, 0.25F, 1.75F, 0.5F)
			.texOffs(119, 25).addBox(-1.0F, -10.25F, -0.12F, 1.5F, 3.0F, 0.25F)
			.texOffs(34, 29).addBox(-0.5F, -1.5F, -0.4F, 1.0F, 1.5F, 0.75F), PartPose.offsetAndRotation(0.0F, 0.0F, -0.4F, 0.0F, 0.0F, -1.693F));
		n30.addOrReplaceChild("p4", CubeListBuilder.create()
			.texOffs(83, 25).addBox(-1.125F, -4.03F, -0.25F, 2.25F, 3.0F, 0.5F)
			.texOffs(236, 25).addBox(-1.375F, -3.575F, -0.38F, 0.5F, 1.75F, 0.75F)
			.texOffs(142, 29).addBox(0.15F, -3.25F, -0.38F, 0.25F, 1.0F, 0.75F)
			.texOffs(144, 29).addBox(-0.875F, -5.46F, -0.18F, 1.5F, 1.5F, 0.25F)
			.texOffs(95, 29).addBox(-0.875F, -5.46F, -0.3F, 0.25F, 1.5F, 0.5F)
			.texOffs(125, 25).addBox(-0.875F, -8.25F, -0.12F, 1.25F, 2.75F, 0.25F)
			.texOffs(38, 29).addBox(-0.5F, -1.5F, -0.4F, 1.0F, 1.5F, 0.75F), PartPose.offsetAndRotation(0.0F, 0.0F, -1.0F, 0.0F, 0.0F, -2.4086F));
		bodyChest.addOrReplaceChild("p8", CubeListBuilder.create().mirror(true)
			.texOffs(170, 19).addBox(-0.1F, -1.25F, -1.0F, 3.5F, 3.0F, 1.25F)
			.texOffs(76, 29).addBox(0.0F, 1.75F, -0.8F, 3.0F, 1.0F, 1.0F)
			.texOffs(42, 32).addBox(1.1F, 2.05F, -0.95F, 1.5F, 0.25F, 0.25F)
			.texOffs(30, 32).addBox(1.25F, -0.6F, -1.2F, 1.5F, 0.5F, 0.25F), PartPose.offsetAndRotation(0.9F, 1.4F, -2.9F, -0.1571F, -0.2967F, -0.0524F));
		bodyChest.addOrReplaceChild("p9", CubeListBuilder.create().mirror(true)
			.texOffs(183, 12).addBox(0.0F, 0.0F, -2.6F, 0.5F, 1.0F, 5.0F)
			.texOffs(234, 29).addBox(-1.6F, 0.0F, -2.9F, 2.0F, 0.75F, 0.5F), PartPose.offsetAndRotation(4.15F, 3.0F, 0.0F, 0.0F, 0.0F, 0.1047F));
		bodyChest.addOrReplaceChild("p10", CubeListBuilder.create().mirror(true)
			.texOffs(194, 12).addBox(0.0F, 0.0F, -2.45F, 0.5F, 1.0F, 5.0F)
			.texOffs(239, 29).addBox(-1.1F, 0.0F, -2.9F, 1.5F, 0.75F, 0.5F), PartPose.offsetAndRotation(4.15F, 4.15F, 0.0F, 0.0F, 0.0F, 0.0349F));
		bodyChest.addOrReplaceChild("p11", CubeListBuilder.create().mirror(true)
			.texOffs(0, 19).addBox(0.0F, 0.0F, -2.3F, 0.5F, 1.0F, 4.75F)
			.texOffs(243, 29).addBox(-0.6F, 0.0F, -2.9F, 1.0F, 0.75F, 0.5F), PartPose.offsetAndRotation(4.15F, 5.3F, 0.0F, 0.0F, 0.0F, -0.0349F));
		bodyChest.addOrReplaceChild("p12", CubeListBuilder.create().mirror(true)
			.texOffs(110, 25).addBox(-0.85F, 0.0F, -0.9F, 1.75F, 1.5F, 1.75F)
			.texOffs(180, 19).addBox(-1.25F, 1.5F, -1.25F, 2.5F, 1.75F, 2.5F)
			.texOffs(84, 29).addBox(-0.85F, 3.2F, -0.9F, 1.75F, 0.25F, 1.75F), PartPose.offsetAndRotation(1.45F, 5.5F, 4.1F, 0.2793F, 0.0F, -0.1222F));
		PartDefinition n41 = bodyChest.addOrReplaceChild("p13", CubeListBuilder.create().mirror(true)
			.texOffs(220, 25).addBox(0.0F, -0.6F, -0.6F, 3.0F, 1.25F, 1.25F), PartPose.offsetAndRotation(2.3F, 1.6F, 4.0F, 0.0F, -0.4887F, -0.1396F));
		PartDefinition n42 = n41.addOrReplaceChild("p0", CubeListBuilder.create(), PartPose.offsetAndRotation(3.0F, 0.0F, 0.0F, 0.0F, 0.1745F, 0.0F));
		n42.addOrReplaceChild("p0", CubeListBuilder.create().mirror(true)
			.texOffs(190, 19).addBox(-1.15F, -1.1F, -1.0F, 2.25F, 2.25F, 2.0F)
			.texOffs(47, 25).addBox(-0.65F, -0.6F, -1.25F, 1.25F, 1.25F, 2.5F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.7854F));
		n42.addOrReplaceChild("p1", CubeListBuilder.create().mirror(true)
			.texOffs(59, 19).addBox(-1.375F, -5.89F, -0.25F, 2.75F, 5.0F, 0.5F)
			.texOffs(199, 19).addBox(1.125F, -5.225F, -0.38F, 0.5F, 3.5F, 0.75F)
			.texOffs(117, 25).addBox(-0.4F, -4.75F, -0.38F, 0.25F, 2.5F, 0.75F)
			.texOffs(19, 29).addBox(-0.875F, -7.98F, -0.18F, 2.0F, 2.0F, 0.25F)
			.texOffs(229, 25).addBox(0.875F, -7.98F, -0.3F, 0.25F, 2.0F, 0.5F)
			.texOffs(79, 25).addBox(-0.625F, -11.25F, -0.12F, 1.75F, 3.25F, 0.25F)
			.texOffs(24, 29).addBox(-0.5F, -1.5F, -0.4F, 1.0F, 1.5F, 0.75F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.9F, 0.0F, 0.0F, 0.384F));
		n42.addOrReplaceChild("p2", CubeListBuilder.create().mirror(true)
			.texOffs(205, 12).addBox(-1.375F, -6.51F, -0.25F, 2.75F, 5.5F, 0.5F)
			.texOffs(141, 19).addBox(1.125F, -5.775F, -0.38F, 0.5F, 4.0F, 0.75F)
			.texOffs(55, 25).addBox(-0.4F, -5.25F, -0.38F, 0.25F, 3.0F, 0.75F)
			.texOffs(231, 25).addBox(-0.875F, -8.82F, -0.18F, 2.0F, 2.25F, 0.25F)
			.texOffs(201, 25).addBox(0.875F, -8.82F, -0.3F, 0.25F, 2.25F, 0.5F)
			.texOffs(57, 25).addBox(-0.625F, -12.25F, -0.12F, 1.75F, 3.5F, 0.25F)
			.texOffs(28, 29).addBox(-0.5F, -1.5F, -0.4F, 1.0F, 1.5F, 0.75F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.25F, 0.0F, 0.0F, 1.0123F));
		n42.addOrReplaceChild("p3", CubeListBuilder.create().mirror(true)
			.texOffs(144, 19).addBox(-1.25F, -5.27F, -0.25F, 2.5F, 4.25F, 0.5F)
			.texOffs(61, 25).addBox(1.0F, -4.675F, -0.38F, 0.5F, 3.0F, 0.75F)
			.texOffs(203, 25).addBox(-0.4F, -4.25F, -0.38F, 0.25F, 2.0F, 0.75F)
			.texOffs(91, 29).addBox(-0.75F, -7.14F, -0.18F, 1.75F, 1.75F, 0.25F)
			.texOffs(32, 29).addBox(0.75F, -7.14F, -0.3F, 0.25F, 1.75F, 0.5F)
			.texOffs(119, 25).addBox(-0.5F, -10.25F, -0.12F, 1.5F, 3.0F, 0.25F)
			.texOffs(34, 29).addBox(-0.5F, -1.5F, -0.4F, 1.0F, 1.5F, 0.75F), PartPose.offsetAndRotation(0.0F, 0.0F, -0.4F, 0.0F, 0.0F, 1.693F));
		n42.addOrReplaceChild("p4", CubeListBuilder.create().mirror(true)
			.texOffs(83, 25).addBox(-1.125F, -4.03F, -0.25F, 2.25F, 3.0F, 0.5F)
			.texOffs(236, 25).addBox(0.875F, -3.575F, -0.38F, 0.5F, 1.75F, 0.75F)
			.texOffs(142, 29).addBox(-0.4F, -3.25F, -0.38F, 0.25F, 1.0F, 0.75F)
			.texOffs(144, 29).addBox(-0.625F, -5.46F, -0.18F, 1.5F, 1.5F, 0.25F)
			.texOffs(95, 29).addBox(0.625F, -5.46F, -0.3F, 0.25F, 1.5F, 0.5F)
			.texOffs(125, 25).addBox(-0.375F, -8.25F, -0.12F, 1.25F, 2.75F, 0.25F)
			.texOffs(38, 29).addBox(-0.5F, -1.5F, -0.4F, 1.0F, 1.5F, 0.75F), PartPose.offsetAndRotation(0.0F, 0.0F, -1.0F, 0.0F, 0.0F, 2.4086F));
		PartDefinition bodyWaist = body.addOrReplaceChild("waist", CubeListBuilder.create()
			.texOffs(95, 12).addBox(-4.4F, 9.5F, -2.45F, 8.75F, 1.25F, 5.0F)
			.texOffs(42, 29).addBox(-1.25F, 9.25F, -3.0F, 2.5F, 1.75F, 0.5F)
			.texOffs(12, 32).addBox(-0.6F, 9.6F, -3.25F, 1.25F, 0.75F, 0.25F), PartPose.ZERO);
		bodyWaist.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(64, 25).addBox(-1.5F, 0.0F, -0.5F, 3.0F, 3.25F, 0.5F)
			.texOffs(148, 29).addBox(-1.0F, 3.25F, -0.4F, 2.0F, 1.5F, 0.25F)
			.texOffs(15, 32).addBox(-0.6F, 4.75F, -0.35F, 1.25F, 0.75F, 0.25F), PartPose.offsetAndRotation(0.0F, 10.7F, -2.75F, -0.1571F, 0.0F, 0.0F));
		bodyWaist.addOrReplaceChild("p1", CubeListBuilder.create()
			.texOffs(89, 25).addBox(-1.4F, 0.0F, -0.4F, 2.5F, 3.0F, 0.5F)
			.texOffs(246, 29).addBox(-1.0F, 3.0F, -0.3F, 1.75F, 1.0F, 0.25F), PartPose.offsetAndRotation(-2.75F, 10.5F, -2.45F, -0.2269F, 0.1571F, 0.192F));
		bodyWaist.addOrReplaceChild("p2", CubeListBuilder.create()
			.texOffs(205, 25).addBox(-1.5F, 0.0F, -0.2F, 3.25F, 2.5F, 0.25F), PartPose.offsetAndRotation(-2.2F, 10.6F, -2.3F, -0.0873F, 0.0F, 0.0349F));
		PartDefinition n51 = bodyWaist.addOrReplaceChild("p3", CubeListBuilder.create()
			.texOffs(115, 0).addBox(-0.6F, -0.75F, -2.25F, 0.5F, 4.0F, 4.5F)
			.texOffs(133, 19).addBox(-0.4F, 3.25F, -1.75F, 0.25F, 1.5F, 3.5F)
			.texOffs(202, 19).addBox(-1.0F, 0.25F, -1.1F, 0.5F, 2.0F, 2.25F)
			.texOffs(48, 29).addBox(-1.25F, 0.75F, -0.6F, 0.25F, 1.0F, 1.25F), PartPose.offsetAndRotation(-4.4F, 10.1F, 0.0F, 0.0F, 0.0F, 0.2967F));
		n51.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(216, 0).addBox(-0.25F, -1.0F, 0.0F, 0.5F, 2.0F, 5.0F)
			.texOffs(212, 25).addBox(-0.12F, -0.6F, 5.0F, 0.25F, 1.25F, 1.5F), PartPose.offsetAndRotation(-0.9F, 1.2F, 0.6F, -0.3142F, -0.3491F, 0.0F));
		bodyWaist.addOrReplaceChild("p4", CubeListBuilder.create()
			.texOffs(243, 19).addBox(-1.75F, 0.0F, 0.0F, 3.25F, 3.5F, 0.5F)
			.texOffs(153, 29).addBox(-1.25F, 3.5F, 0.05F, 2.25F, 1.5F, 0.25F), PartPose.offsetAndRotation(-2.1F, 10.5F, 2.5F, 0.2967F, -0.1396F, 0.1047F));
		bodyWaist.addOrReplaceChild("p5", CubeListBuilder.create()
			.texOffs(128, 25).addBox(-1.5F, 0.0F, 0.0F, 3.5F, 2.75F, 0.25F), PartPose.offsetAndRotation(-2.2F, 10.6F, 2.3F, 0.0873F, 0.0F, 0.0349F));
		bodyWaist.addOrReplaceChild("p6", CubeListBuilder.create().mirror(true)
			.texOffs(89, 25).addBox(-1.1F, 0.0F, -0.4F, 2.5F, 3.0F, 0.5F)
			.texOffs(246, 29).addBox(-0.75F, 3.0F, -0.3F, 1.75F, 1.0F, 0.25F), PartPose.offsetAndRotation(2.75F, 10.5F, -2.45F, -0.2269F, -0.1571F, -0.192F));
		bodyWaist.addOrReplaceChild("p7", CubeListBuilder.create().mirror(true)
			.texOffs(205, 25).addBox(-1.75F, 0.0F, -0.2F, 3.25F, 2.5F, 0.25F), PartPose.offsetAndRotation(2.2F, 10.6F, -2.3F, -0.0873F, 0.0F, -0.0349F));
		PartDefinition n57 = bodyWaist.addOrReplaceChild("p8", CubeListBuilder.create().mirror(true)
			.texOffs(115, 0).addBox(0.1F, -0.75F, -2.25F, 0.5F, 4.0F, 4.5F)
			.texOffs(133, 19).addBox(0.15F, 3.25F, -1.75F, 0.25F, 1.5F, 3.5F)
			.texOffs(202, 19).addBox(0.5F, 0.25F, -1.1F, 0.5F, 2.0F, 2.25F)
			.texOffs(48, 29).addBox(1.0F, 0.75F, -0.6F, 0.25F, 1.0F, 1.25F), PartPose.offsetAndRotation(4.4F, 10.1F, 0.0F, 0.0F, 0.0F, -0.2967F));
		n57.addOrReplaceChild("p0", CubeListBuilder.create().mirror(true)
			.texOffs(216, 0).addBox(-0.25F, -1.0F, 0.0F, 0.5F, 2.0F, 5.0F)
			.texOffs(212, 25).addBox(-0.13F, -0.6F, 5.0F, 0.25F, 1.25F, 1.5F), PartPose.offsetAndRotation(0.9F, 1.2F, 0.6F, -0.3142F, 0.3491F, 0.0F));
		bodyWaist.addOrReplaceChild("p9", CubeListBuilder.create().mirror(true)
			.texOffs(243, 19).addBox(-1.5F, 0.0F, 0.0F, 3.25F, 3.5F, 0.5F)
			.texOffs(153, 29).addBox(-1.0F, 3.5F, 0.05F, 2.25F, 1.5F, 0.25F), PartPose.offsetAndRotation(2.1F, 10.5F, 2.5F, 0.2967F, 0.1396F, -0.1047F));
		bodyWaist.addOrReplaceChild("p10", CubeListBuilder.create().mirror(true)
			.texOffs(128, 25).addBox(-2.0F, 0.0F, 0.0F, 3.5F, 2.75F, 0.25F), PartPose.offsetAndRotation(2.2F, 10.6F, 2.3F, 0.0873F, 0.0F, -0.0349F));
		PartDefinition rightArmArm = rightArm.addOrReplaceChild("arm", CubeListBuilder.create()
			.texOffs(11, 19).addBox(-3.3F, 2.9F, -2.3F, 4.5F, 1.0F, 4.75F)
			.texOffs(45, 0).addBox(-3.5F, 3.9F, -2.55F, 5.0F, 4.75F, 5.0F)
			.texOffs(37, 12).addBox(-3.75F, 3.75F, -2.8F, 5.25F, 1.0F, 5.5F)
			.texOffs(95, 25).addBox(-2.6F, 5.1F, -2.9F, 3.25F, 3.25F, 0.25F)
			.texOffs(239, 25).addBox(-1.4F, 5.5F, -3.1F, 0.75F, 2.25F, 0.25F)
			.texOffs(212, 12).addBox(-3.6F, 8.6F, -2.7F, 5.0F, 0.75F, 5.25F)
			.texOffs(233, 12).addBox(-3.35F, 9.25F, -2.35F, 4.75F, 1.25F, 4.75F)
			.texOffs(18, 32).addBox(-3.4F, 9.3F, -2.6F, 4.25F, 0.5F, 0.5F), PartPose.ZERO);
		PartDefinition n61 = rightArmArm.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(75, 0).addBox(-2.5F, -1.5F, -2.9F, 4.0F, 3.0F, 5.75F)
			.texOffs(66, 19).addBox(-1.9F, -2.25F, -2.4F, 3.0F, 0.75F, 4.75F)
			.texOffs(227, 0).addBox(-2.75F, 1.5F, -3.05F, 3.25F, 0.75F, 6.0F)
			.texOffs(203, 29).addBox(-1.6F, -0.6F, -3.15F, 2.0F, 1.25F, 0.25F)
			.texOffs(34, 32).addBox(-1.3F, -0.3F, -3.3F, 1.5F, 0.5F, 0.25F), PartPose.offsetAndRotation(-1.5F, -0.9F, 0.0F, 0.0F, 0.0F, 0.2269F));
		n61.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(65, 0).addBox(-0.6F, -2.5F, -2.1F, 0.5F, 5.0F, 4.25F)
			.texOffs(208, 19).addBox(-0.45F, -4.0F, -1.4F, 0.25F, 1.5F, 2.75F)
			.texOffs(251, 19).addBox(-0.9F, -1.6F, -0.35F, 0.25F, 3.25F, 0.75F)
			.texOffs(0, 25).addBox(-0.75F, 1.25F, -1.6F, 0.25F, 0.75F, 3.25F), PartPose.offsetAndRotation(-2.5F, -0.2F, 0.0F, 0.0F, 0.0F, -0.3491F));
		PartDefinition n63 = rightArmArm.addOrReplaceChild("p1", CubeListBuilder.create()
			.texOffs(207, 0).addBox(-0.75F, -1.0F, -1.75F, 0.75F, 3.75F, 3.5F)
			.texOffs(7, 25).addBox(-1.0F, -0.4F, -0.9F, 0.25F, 2.25F, 1.75F), PartPose.offsetAndRotation(-3.7F, 5.4F, 0.1F, 0.0F, 0.0F, 0.0873F));
		n63.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(123, 12).addBox(-0.25F, -0.9F, 0.0F, 0.5F, 1.75F, 4.5F)
			.texOffs(241, 25).addBox(-0.12F, -0.6F, 4.5F, 0.25F, 1.0F, 1.5F), PartPose.offsetAndRotation(-0.5F, -0.4F, 1.2F, 0.6632F, -0.2094F, 0.0F));
		n63.addOrReplaceChild("p1", CubeListBuilder.create()
			.texOffs(150, 19).addBox(-0.25F, 0.0F, -1.1F, 0.5F, 2.5F, 2.25F)
			.texOffs(136, 25).addBox(-0.12F, 2.5F, -0.75F, 0.25F, 1.5F, 1.5F), PartPose.offsetAndRotation(-0.45F, 2.2F, 0.0F, 0.0F, 0.0F, 0.0698F));
		PartDefinition leftArmArm = leftArm.addOrReplaceChild("arm", CubeListBuilder.create().mirror(true)
			.texOffs(11, 19).addBox(-1.2F, 2.9F, -2.3F, 4.5F, 1.0F, 4.75F)
			.texOffs(45, 0).addBox(-1.5F, 3.9F, -2.55F, 5.0F, 4.75F, 5.0F)
			.texOffs(37, 12).addBox(-1.5F, 3.75F, -2.8F, 5.25F, 1.0F, 5.5F)
			.texOffs(95, 25).addBox(-0.65F, 5.1F, -2.9F, 3.25F, 3.25F, 0.25F)
			.texOffs(239, 25).addBox(0.65F, 5.5F, -3.1F, 0.75F, 2.25F, 0.25F)
			.texOffs(212, 12).addBox(-1.4F, 8.6F, -2.7F, 5.0F, 0.75F, 5.25F)
			.texOffs(233, 12).addBox(-1.4F, 9.25F, -2.35F, 4.75F, 1.25F, 4.75F)
			.texOffs(18, 32).addBox(-0.85F, 9.3F, -2.6F, 4.25F, 0.5F, 0.5F), PartPose.ZERO);
		PartDefinition n66 = leftArmArm.addOrReplaceChild("p0", CubeListBuilder.create().mirror(true)
			.texOffs(75, 0).addBox(-1.5F, -1.5F, -2.9F, 4.0F, 3.0F, 5.75F)
			.texOffs(66, 19).addBox(-1.1F, -2.25F, -2.4F, 3.0F, 0.75F, 4.75F)
			.texOffs(227, 0).addBox(-0.5F, 1.5F, -3.05F, 3.25F, 0.75F, 6.0F)
			.texOffs(203, 29).addBox(-0.4F, -0.6F, -3.15F, 2.0F, 1.25F, 0.25F)
			.texOffs(34, 32).addBox(-0.2F, -0.3F, -3.3F, 1.5F, 0.5F, 0.25F), PartPose.offsetAndRotation(1.5F, -0.9F, 0.0F, 0.0F, 0.0F, -0.2269F));
		n66.addOrReplaceChild("p0", CubeListBuilder.create().mirror(true)
			.texOffs(65, 0).addBox(0.1F, -2.5F, -2.1F, 0.5F, 5.0F, 4.25F)
			.texOffs(208, 19).addBox(0.2F, -4.0F, -1.4F, 0.25F, 1.5F, 2.75F)
			.texOffs(251, 19).addBox(0.65F, -1.6F, -0.35F, 0.25F, 3.25F, 0.75F)
			.texOffs(0, 25).addBox(0.5F, 1.25F, -1.6F, 0.25F, 0.75F, 3.25F), PartPose.offsetAndRotation(2.5F, -0.2F, 0.0F, 0.0F, 0.0F, 0.3491F));
		PartDefinition n68 = leftArmArm.addOrReplaceChild("p1", CubeListBuilder.create().mirror(true)
			.texOffs(207, 0).addBox(0.0F, -1.0F, -1.75F, 0.75F, 3.75F, 3.5F)
			.texOffs(7, 25).addBox(0.75F, -0.4F, -0.9F, 0.25F, 2.25F, 1.75F), PartPose.offsetAndRotation(3.7F, 5.4F, 0.1F, 0.0F, 0.0F, -0.0873F));
		n68.addOrReplaceChild("p0", CubeListBuilder.create().mirror(true)
			.texOffs(123, 12).addBox(-0.25F, -0.9F, 0.0F, 0.5F, 1.75F, 4.5F)
			.texOffs(241, 25).addBox(-0.13F, -0.6F, 4.5F, 0.25F, 1.0F, 1.5F), PartPose.offsetAndRotation(0.5F, -0.4F, 1.2F, 0.6632F, 0.2094F, 0.0F));
		n68.addOrReplaceChild("p1", CubeListBuilder.create().mirror(true)
			.texOffs(150, 19).addBox(-0.25F, 0.0F, -1.1F, 0.5F, 2.5F, 2.25F)
			.texOffs(136, 25).addBox(-0.13F, 2.5F, -0.75F, 0.25F, 1.5F, 1.5F), PartPose.offsetAndRotation(0.45F, 2.2F, 0.0F, 0.0F, 0.0F, -0.0698F));
		PartDefinition rightLegThigh = rightLeg.addOrReplaceChild("thigh", CubeListBuilder.create()
			.texOffs(101, 19).addBox(-2.35F, 3.3F, -2.35F, 4.75F, 0.5F, 4.75F)
			.texOffs(59, 12).addBox(-2.95F, 0.9F, -1.6F, 0.5F, 3.25F, 3.25F)
			.texOffs(245, 25).addBox(-3.1F, 1.6F, -0.4F, 0.25F, 1.75F, 0.75F)
			.texOffs(133, 12).addBox(-2.35F, 4.9F, -2.35F, 4.75F, 1.5F, 4.75F), PartPose.ZERO);
		rightLegThigh.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(11, 25).addBox(-2.0F, -1.5F, -1.0F, 4.0F, 3.0F, 1.0F)
			.texOffs(158, 29).addBox(-1.25F, -2.75F, -0.7F, 2.5F, 1.25F, 0.5F)
			.texOffs(247, 25).addBox(-1.0F, -0.9F, -1.4F, 2.0F, 2.0F, 0.5F)
			.texOffs(28, 32).addBox(-0.4F, -2.2F, -0.95F, 0.75F, 0.75F, 0.25F), PartPose.offsetAndRotation(-0.1F, 5.1F, -2.35F, 0.1222F, 0.0F, 0.0F));
		rightLegThigh.addOrReplaceChild("p1", CubeListBuilder.create()
			.texOffs(164, 19).addBox(-0.5F, -1.1F, -1.1F, 0.5F, 2.25F, 2.25F)
			.texOffs(252, 25).addBox(-0.75F, -0.6F, -0.6F, 0.25F, 1.25F, 1.25F), PartPose.offsetAndRotation(-2.55F, 5.4F, 0.0F, 0.7854F, 0.0F, 0.0F));
		PartDefinition rightLegBoot = rightLeg.addOrReplaceChild("boot", CubeListBuilder.create()
			.texOffs(95, 0).addBox(-2.55F, 6.5F, -2.55F, 5.0F, 3.75F, 5.0F)
			.texOffs(152, 12).addBox(-2.8F, 6.25F, -2.75F, 5.25F, 0.75F, 5.5F)
			.texOffs(82, 19).addBox(-2.35F, 10.25F, -2.35F, 4.75F, 0.75F, 4.75F)
			.texOffs(143, 0).addBox(-2.45F, 11.0F, -4.0F, 4.75F, 1.25F, 6.75F)
			.texOffs(208, 29).addBox(-1.75F, 10.9F, -4.75F, 3.25F, 0.75F, 0.75F)
			.texOffs(140, 25).addBox(-1.0F, 10.0F, 2.4F, 1.75F, 2.0F, 1.0F), PartPose.ZERO);
		rightLegBoot.addOrReplaceChild("p0", CubeListBuilder.create()
			.texOffs(102, 25).addBox(-1.6F, -0.6F, -1.0F, 3.0F, 2.5F, 1.0F)
			.texOffs(146, 25).addBox(-1.1F, 2.0F, -0.85F, 2.0F, 2.25F, 0.75F)
			.texOffs(123, 25).addBox(-0.35F, 0.1F, -1.25F, 0.75F, 3.0F, 0.25F)
			.texOffs(216, 29).addBox(-1.9F, 0.6F, -0.7F, 3.75F, 0.75F, 0.75F), PartPose.offsetAndRotation(-0.1F, 6.5F, -2.6F, -0.0873F, 0.0F, 0.0F));
		rightLegBoot.addOrReplaceChild("p1", CubeListBuilder.create()
			.texOffs(21, 25).addBox(-1.6F, 0.0F, 0.0F, 3.0F, 2.75F, 1.25F)
			.texOffs(51, 29).addBox(-1.1F, 2.75F, 0.1F, 2.0F, 1.25F, 1.0F)
			.texOffs(164, 29).addBox(-0.75F, 0.75F, 1.25F, 1.5F, 1.5F, 0.25F)
			.texOffs(38, 32).addBox(-0.75F, 4.0F, 0.35F, 1.5F, 0.25F, 0.5F), PartPose.offsetAndRotation(-0.1F, 6.6F, 2.4F, 0.1396F, 0.0F, 0.0F));
		rightLegBoot.addOrReplaceChild("p2", CubeListBuilder.create()
			.texOffs(30, 25).addBox(-2.0F, -0.4F, -2.6F, 4.0F, 1.25F, 2.75F)
			.texOffs(57, 29).addBox(-0.5F, -0.65F, -2.4F, 1.0F, 0.25F, 2.0F), PartPose.offsetAndRotation(-0.15F, 10.5F, -1.6F, 0.2967F, 0.0F, 0.0F));
		rightLegBoot.addOrReplaceChild("p3", CubeListBuilder.create()
			.texOffs(71, 25).addBox(-0.5F, -1.1F, -0.5F, 0.75F, 2.25F, 1.5F)
			.texOffs(67, 12).addBox(-0.35F, -1.25F, 1.0F, 0.5F, 2.5F, 4.0F)
			.texOffs(214, 19).addBox(-0.23F, -1.0F, 5.0F, 0.25F, 1.75F, 2.5F)
			.texOffs(216, 25).addBox(-0.17F, -0.75F, 7.5F, 0.25F, 1.25F, 1.5F)
			.texOffs(152, 25).addBox(-0.5F, -0.2F, 1.5F, 0.75F, 0.25F, 2.75F), PartPose.offsetAndRotation(-2.55F, 8.1F, 0.6F, 0.2793F, -0.5236F, 0.0F));
		rightLegBoot.addOrReplaceChild("p4", CubeListBuilder.create()
			.texOffs(156, 19).addBox(-0.3F, -0.6F, 0.0F, 0.5F, 1.25F, 3.5F)
			.texOffs(97, 29).addBox(-0.17F, -0.4F, 3.5F, 0.25F, 0.75F, 1.25F), PartPose.offsetAndRotation(-2.5F, 9.6F, 1.0F, -0.1047F, -0.4189F, 0.0F));
		PartDefinition leftLegThigh = leftLeg.addOrReplaceChild("thigh", CubeListBuilder.create().mirror(true)
			.texOffs(101, 19).addBox(-2.4F, 3.3F, -2.35F, 4.75F, 0.5F, 4.75F)
			.texOffs(59, 12).addBox(2.45F, 0.9F, -1.6F, 0.5F, 3.25F, 3.25F)
			.texOffs(245, 25).addBox(2.85F, 1.6F, -0.4F, 0.25F, 1.75F, 0.75F)
			.texOffs(133, 12).addBox(-2.4F, 4.9F, -2.35F, 4.75F, 1.5F, 4.75F), PartPose.ZERO);
		leftLegThigh.addOrReplaceChild("p0", CubeListBuilder.create().mirror(true)
			.texOffs(11, 25).addBox(-2.0F, -1.5F, -1.0F, 4.0F, 3.0F, 1.0F)
			.texOffs(158, 29).addBox(-1.25F, -2.75F, -0.7F, 2.5F, 1.25F, 0.5F)
			.texOffs(247, 25).addBox(-1.0F, -0.9F, -1.4F, 2.0F, 2.0F, 0.5F)
			.texOffs(28, 32).addBox(-0.35F, -2.2F, -0.95F, 0.75F, 0.75F, 0.25F), PartPose.offsetAndRotation(0.1F, 5.1F, -2.35F, 0.1222F, 0.0F, 0.0F));
		leftLegThigh.addOrReplaceChild("p1", CubeListBuilder.create().mirror(true)
			.texOffs(164, 19).addBox(0.0F, -1.1F, -1.1F, 0.5F, 2.25F, 2.25F)
			.texOffs(252, 25).addBox(0.5F, -0.6F, -0.6F, 0.25F, 1.25F, 1.25F), PartPose.offsetAndRotation(2.55F, 5.4F, 0.0F, 0.7854F, 0.0F, 0.0F));
		PartDefinition leftLegBoot = leftLeg.addOrReplaceChild("boot", CubeListBuilder.create().mirror(true)
			.texOffs(95, 0).addBox(-2.45F, 6.5F, -2.55F, 5.0F, 3.75F, 5.0F)
			.texOffs(152, 12).addBox(-2.45F, 6.25F, -2.75F, 5.25F, 0.75F, 5.5F)
			.texOffs(82, 19).addBox(-2.4F, 10.25F, -2.35F, 4.75F, 0.75F, 4.75F)
			.texOffs(143, 0).addBox(-2.3F, 11.0F, -4.0F, 4.75F, 1.25F, 6.75F)
			.texOffs(208, 29).addBox(-1.5F, 10.9F, -4.75F, 3.25F, 0.75F, 0.75F)
			.texOffs(140, 25).addBox(-0.75F, 10.0F, 2.4F, 1.75F, 2.0F, 1.0F), PartPose.ZERO);
		leftLegBoot.addOrReplaceChild("p0", CubeListBuilder.create().mirror(true)
			.texOffs(102, 25).addBox(-1.4F, -0.6F, -1.0F, 3.0F, 2.5F, 1.0F)
			.texOffs(146, 25).addBox(-0.9F, 2.0F, -0.85F, 2.0F, 2.25F, 0.75F)
			.texOffs(123, 25).addBox(-0.4F, 0.1F, -1.25F, 0.75F, 3.0F, 0.25F)
			.texOffs(216, 29).addBox(-1.85F, 0.6F, -0.7F, 3.75F, 0.75F, 0.75F), PartPose.offsetAndRotation(0.1F, 6.5F, -2.6F, -0.0873F, 0.0F, 0.0F));
		leftLegBoot.addOrReplaceChild("p1", CubeListBuilder.create().mirror(true)
			.texOffs(21, 25).addBox(-1.4F, 0.0F, 0.0F, 3.0F, 2.75F, 1.25F)
			.texOffs(51, 29).addBox(-0.9F, 2.75F, 0.1F, 2.0F, 1.25F, 1.0F)
			.texOffs(164, 29).addBox(-0.75F, 0.75F, 1.25F, 1.5F, 1.5F, 0.25F)
			.texOffs(38, 32).addBox(-0.75F, 4.0F, 0.35F, 1.5F, 0.25F, 0.5F), PartPose.offsetAndRotation(0.1F, 6.6F, 2.4F, 0.1396F, 0.0F, 0.0F));
		leftLegBoot.addOrReplaceChild("p2", CubeListBuilder.create().mirror(true)
			.texOffs(30, 25).addBox(-2.0F, -0.4F, -2.6F, 4.0F, 1.25F, 2.75F)
			.texOffs(57, 29).addBox(-0.5F, -0.65F, -2.4F, 1.0F, 0.25F, 2.0F), PartPose.offsetAndRotation(0.15F, 10.5F, -1.6F, 0.2967F, 0.0F, 0.0F));
		leftLegBoot.addOrReplaceChild("p3", CubeListBuilder.create().mirror(true)
			.texOffs(71, 25).addBox(-0.25F, -1.1F, -0.5F, 0.75F, 2.25F, 1.5F)
			.texOffs(67, 12).addBox(-0.15F, -1.25F, 1.0F, 0.5F, 2.5F, 4.0F)
			.texOffs(214, 19).addBox(-0.02F, -1.0F, 5.0F, 0.25F, 1.75F, 2.5F)
			.texOffs(216, 25).addBox(-0.08F, -0.75F, 7.5F, 0.25F, 1.25F, 1.5F)
			.texOffs(152, 25).addBox(-0.25F, -0.2F, 1.5F, 0.75F, 0.25F, 2.75F), PartPose.offsetAndRotation(2.55F, 8.1F, 0.6F, 0.2793F, 0.5236F, 0.0F));
		leftLegBoot.addOrReplaceChild("p4", CubeListBuilder.create().mirror(true)
			.texOffs(156, 19).addBox(-0.2F, -0.6F, 0.0F, 0.5F, 1.25F, 3.5F)
			.texOffs(97, 29).addBox(-0.08F, -0.4F, 3.5F, 0.25F, 0.75F, 1.25F), PartPose.offsetAndRotation(2.5F, 9.6F, 1.0F, -0.1047F, 0.4189F, 0.0F));

		return LayerDefinition.create(mesh, 256, 64);
	}
}
