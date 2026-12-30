// Only patch vanilla operations with no matching Forge event. Pass through when no source is enabled.
function initializeCoreMod() {
  var Op=Java.type('org.objectweb.asm.Opcodes');
  var Var=Java.type('org.objectweb.asm.tree.VarInsnNode');
  var Call=Java.type('org.objectweb.asm.tree.MethodInsnNode');
  var List=Java.type('org.objectweb.asm.tree.InsnList');
  var Insn=Java.type('org.objectweb.asm.tree.InsnNode');
  var Label=Java.type('org.objectweb.asm.tree.LabelNode');
  var Jump=Java.type('org.objectweb.asm.tree.JumpInsnNode');
  var rows=[
    ["net.minecraft.world.entity.projectile.Arrow","m_7941_","()Lnet/minecraft/world/item/ItemStack;","ProjectilePowers.pickup","return","0","(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/projectile/AbstractArrow;)Lnet/minecraft/world/item/ItemStack;"],
    ["net.minecraft.world.entity.projectile.SpectralArrow","m_7941_","()Lnet/minecraft/world/item/ItemStack;","ProjectilePowers.pickup","return","0","(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/projectile/AbstractArrow;)Lnet/minecraft/world/item/ItemStack;"],
    ["net.minecraft.world.entity.player.Player","m_6041_","()F","WearablePowers.stride","return","0","(FLnet/minecraft/world/entity/player/Player;)F"],
    ["net.minecraft.world.entity.Entity","m_274421_","()F","WearablePowers.step","return","0","(FLnet/minecraft/world/entity/Entity;)F"],
    ["net.minecraft.world.entity.player.Player","m_6063_","()Z","WearablePowers.drift","return","0","(ZLnet/minecraft/world/entity/player/Player;)Z"],
    ["net.minecraft.world.entity.Entity","m_6845_","(Z)V","WearablePowers.anchor","cancel","0","(Lnet/minecraft/world/entity/Entity;)Z"],
    ["net.minecraft.world.entity.Entity","m_20321_","(Z)V","WearablePowers.anchor","cancel","0","(Lnet/minecraft/world/entity/Entity;)Z"],
    ["net.minecraft.world.level.block.SweetBerryBushBlock","m_7892_","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;)V","WearablePowers.berries","cancel","4","(Lnet/minecraft/world/entity/Entity;)Z"],
    ["net.minecraft.world.level.block.FarmBlock","m_142072_","(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;F)V","WearablePowers.cushion","cancel","4F5","(Lnet/minecraft/world/entity/Entity;F)Z"],
    ["net.minecraft.world.level.block.TurtleEggBlock","m_142072_","(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;F)V","WearablePowers.cushion","cancel","4F5","(Lnet/minecraft/world/entity/Entity;F)Z"],
    ["net.minecraft.world.level.block.TurtleEggBlock","m_141947_","(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/Entity;)V","WearablePowers.soft","cancel","4","(Lnet/minecraft/world/entity/Entity;)Z"],
    ["net.minecraft.world.level.block.BigDripleafBlock","m_7892_","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;)V","WearablePowers.soft","cancel","4","(Lnet/minecraft/world/entity/Entity;)Z"],
    ["net.minecraft.world.entity.PathfinderMob","m_6119_","()V","ExplorerPowers.slack","leash","0","(Lnet/minecraft/world/entity/PathfinderMob;)F"],
    ["net.minecraft.world.entity.projectile.FireworkRocketEntity","m_37080_","()V","ExplorerPowers.burst","start","0","(Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;)V"],
    ["net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity","m_155013_","(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;)V","TimedPowers.before","both","3","(Lnet/minecraft/world/level/block/entity/BlockEntity;)V"],
    ["net.minecraft.world.level.block.entity.CampfireBlockEntity","m_155306_","(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/CampfireBlockEntity;)V","TimedPowers.before","both","3","(Lnet/minecraft/world/level/block/entity/BlockEntity;)V"],
    ["net.minecraft.world.level.block.entity.BrewingStandBlockEntity","m_155285_","(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BrewingStandBlockEntity;)V","TimedPowers.before","both","3","(Lnet/minecraft/world/level/block/entity/BlockEntity;)V"],
    ["net.minecraft.world.level.block.ComposterBlock","m_269330_","(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/level/block/state/BlockState;","TimedPowers.compost","return","123","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"],
    ["net.minecraft.world.level.block.entity.HopperBlockEntity","m_155578_","(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/HopperBlockEntity;Ljava/util/function/BooleanSupplier;)Z","StoragePowers.transfer","return","3","(ZLnet/minecraft/world/level/block/entity/BlockEntity;)Z"],
    ["net.minecraft.world.Container","m_7013_","(ILnet/minecraft/world/item/ItemStack;)Z","StoragePowers.filter","return","02","(ZLnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;)Z"],
    ["net.minecraft.world.level.block.entity.HopperBlockEntity","m_271906_","(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/core/Direction;)Z","StoragePowers.reserve","return","12","(ZLnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;)Z"],
    ["net.minecraft.world.level.block.entity.HopperBlockEntity","m_59326_","(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/item/ItemStack;","StoragePowers.overflow","return","01","(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;)Lnet/minecraft/world/item/ItemStack;"],
    ["net.minecraft.world.level.block.entity.HopperBlockEntity","m_59385_","(Lnet/minecraft/world/Container;Lnet/minecraft/core/Direction;)Z","StoragePowers.full","return","0","(ZLnet/minecraft/world/Container;)Z"],
    ["net.minecraftforge.items.ItemHandlerHelper","insertItemStacked","(Lnet/minecraftforge/items/IItemHandler;Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;","StoragePowers.stackedOverflow","return","0I2","(Lnet/minecraft/world/item/ItemStack;Lnet/minecraftforge/items/IItemHandler;Z)Lnet/minecraft/world/item/ItemStack;"],
    ["net.minecraftforge.items.VanillaInventoryCodeHooks","putStackInInventoryAllSlots","(Lnet/minecraft/world/level/block/entity/BlockEntity;Ljava/lang/Object;Lnet/minecraftforge/items/IItemHandler;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;","StoragePowers.dropperOverflow","return","02","(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraftforge/items/IItemHandler;)Lnet/minecraft/world/item/ItemStack;"],
    ["net.minecraftforge.items.ItemHandlerHelper","insertItem","(Lnet/minecraftforge/items/IItemHandler;Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;","StoragePowers.overflow","return","0I2","(Lnet/minecraft/world/item/ItemStack;Lnet/minecraftforge/items/IItemHandler;Z)Lnet/minecraft/world/item/ItemStack;"],
    ["net.minecraft.world.entity.vehicle.Boat","m_8119_","()V","StoragePowers.vehicle","return","0","(Lnet/minecraft/world/entity/Entity;)V"],
    ["net.minecraft.world.entity.vehicle.AbstractMinecart","m_8119_","()V","StoragePowers.vehicle","return","0","(Lnet/minecraft/world/entity/Entity;)V"],
    ["net.minecraft.world.entity.Entity","m_5552_","(Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;","StoragePowers.drop","start","01","(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V"],
    ["net.minecraft.world.level.block.entity.BellBlockEntity","m_58834_","(Lnet/minecraft/core/Direction;)V","EnvironmentPowers.bell","start","0","(Lnet/minecraft/world/level/block/entity/BlockEntity;)V"],
    ["net.minecraft.world.entity.player.Player","m_36130_","(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;FZZ)Ljava/util/Optional;","EnvironmentPowers.arrival","return","01I3I4","(Ljava/util/Optional;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;ZZ)Ljava/util/Optional;"],
    ["net.minecraft.world.inventory.BeaconMenu","m_219972_","(Ljava/util/Optional;Ljava/util/Optional;)V","EnvironmentPowers.configure","start","0","(Lnet/minecraft/world/inventory/AbstractContainerMenu;)V"],
    ["net.minecraftforge.common.extensions.IForgeBlockState","getLightEmission","(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)I","CircuitPowers.light","return","12","(ILnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)I"],
    ["net.minecraft.world.level.block.state.BlockBehaviour","m_6378_","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I","CircuitPowers.signal","return","123","(ILnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)I"],
    ["net.minecraft.world.level.block.LeverBlock","m_6378_","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I","CircuitPowers.signal","return","123","(ILnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)I"],
    ["net.minecraft.world.level.block.LeverBlock","m_6376_","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I","CircuitPowers.signal","return","123","(ILnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)I"],
    ["net.minecraftforge.common.extensions.IForgeBlock","canConnectRedstone","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z","CircuitPowers.source","return","1234","(ZLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"],
    ["net.minecraft.world.level.block.entity.DispenserBlockEntity","m_222761_","(Lnet/minecraft/util/RandomSource;)I","CircuitPowers.slot","return","0","(ILnet/minecraft/world/level/block/entity/BlockEntity;)I"],
    ["net.minecraft.world.level.block.DispenserBlock","m_5824_","(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V","CircuitPowers.before","both","12","(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V"],
    ["net.minecraft.world.level.block.DropperBlock","m_5824_","(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V","CircuitPowers.before","both","12","(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V"],
    ["net.minecraft.world.level.block.DispenserBlock","m_6861_","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/BlockPos;Z)V","CircuitPowers.bursting","cancel","23","(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"],
    ["net.minecraft.world.level.block.ObserverBlock","m_55092_","(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)V","CircuitPowers.observing","cancel","12","(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"],
    ["net.minecraft.world.level.block.ObserverBlock","m_213897_","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V","CircuitPowers.observing","cancel","23","(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"],
    ["net.minecraft.world.level.block.ButtonBlock","m_213897_","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V","CircuitPowers.holding","cancel","23","(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Z"],
    ["net.minecraft.world.level.block.BasePressurePlateBlock","m_152143_","(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)V","CircuitPowers.plate","cancel","23","(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"],
    ["net.minecraft.world.level.block.DaylightDetectorBlock","m_52410_","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V","CircuitPowers.daylight","cancel","12","(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"],
    ["net.minecraft.world.level.block.piston.PistonStructureResolver","m_60433_","(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z","CircuitPowers.limit","depth","0","(Lnet/minecraft/world/level/block/piston/PistonStructureResolver;)I"],
    ["net.minecraft.world.level.block.piston.PistonBaseBlock","m_60177_","(Lnet/minecraft/world/level/SignalGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z","CircuitPowers.delay","return","123","(ZLnet/minecraft/world/level/SignalGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"],
    ["net.minecraft.world.level.block.piston.PistonBaseBlock","m_8133_","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;II)Z","CircuitPowers.release","release","23","(ILnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)I"],
    ["net.minecraft.world.inventory.AnvilMenu","m_6640_","()V","WorkshopPowers.result","return","0","(Lnet/minecraft/world/inventory/AbstractContainerMenu;)V"],
    ["net.minecraft.world.inventory.GrindstoneMenu","m_39593_","()V","WorkshopPowers.result","return","0","(Lnet/minecraft/world/inventory/AbstractContainerMenu;)V"],
    ["net.minecraft.world.inventory.SmithingMenu","m_142365_","(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V","WorkshopPowers.before","both","1","(Lnet/minecraft/world/entity/player/Player;)V"],
    ["net.minecraft.world.inventory.ResultSlot","m_142406_","(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V","WorkshopPowers.before","both","1","(Lnet/minecraft/world/entity/player/Player;)V"],
    ["net.minecraft.client.gui.MapRenderer","m_168771_","(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/level/saveddata/maps/MapItemSavedData;ZI)V","client/PowerDisplay.contour","map","I34I5","(ILnet/minecraft/world/level/saveddata/maps/MapItemSavedData;Z)Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData;"],
    ["net.minecraft.client.renderer.LightTexture","m_109881_","(F)V","client/PowerDisplay.brighten","scope","","(Lorg/joml/Vector3f;)V"],
    ["net.minecraftforge.items.wrapper.InvWrapper","extractItem","(IIZ)Lnet/minecraft/world/item/ItemStack;","StoragePowers.extract","amount","0I1I2","(Lnet/minecraftforge/items/wrapper/InvWrapper;II)I"],
    ["net.minecraft.client.renderer.entity.ItemRenderer","m_115143_","(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V","client/InlayDisplay.item","item","145I68","(Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/resources/model/BakedModel;)V"],
    ["net.minecraft.world.level.block.SoulFireBlock","m_7898_","(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z","FieldTools.soulfire","return","23","(ZLnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"]
  ];
  function code(row){
    var ins=new List(),kind=Op.ALOAD;
    for(var i=0;i<row[5].length;i++){
      var c=row[5].charAt(i);
      if(c=="I"){kind=Op.ILOAD;continue;}
      if(c=="F"){kind=Op.FLOAD;continue;}
      ins.add(new Var(kind,parseInt(c,16)));kind=Op.ALOAD;
    }
    var hook=row[3].split('.');
    ins.add(new Call(Op.INVOKESTATIC,"dev/luminancy/"+hook[0],hook[1],row[6],false));
    if(row[4]=="cancel"){
      var skip=new Label();
      ins.add(new Jump(Op.IFEQ,skip));
      ins.add(new Insn(Op.RETURN));ins.add(skip);
    }
    return ins;
  }
  function patch(row){
    return {target:{type:"METHOD",class:row[0],methodName:row[1],methodDesc:row[2]},
      transformer:function(m){
        var mode=row[4],nodes=m.instructions.toArray();
        if(mode=="amount"){var amt=code(row);amt.add(new Var(Op.ISTORE,2));m.instructions.insert(amt);}
        if(mode=="item"){
          var pop=Java.type("net.minecraftforge.coremod.api.ASMAPI").mapMethod("m_85849_");
          for(var k=nodes.length-1;k>=0;k--){
            if(nodes[k].getOpcode()==Op.INVOKEVIRTUAL && nodes[k].name==pop){
              m.instructions.insertBefore(nodes[k],code(row));break;
            }
          }
        }
        if(mode=="map"){var map=code(row);map.add(new Var(Op.ASTORE,4));m.instructions.insert(map);}
        if(mode=="both"){m.instructions.insert(code(row));row[3]=row[3].replace(".before",".after");mode="return";}
        if(mode=="start"||mode=="cancel")m.instructions.insert(code(row));
        else for(var j=0;j<nodes.length;j++){
          var n=nodes[j],op=n.getOpcode();
          if(mode=="scope" && op==Op.INVOKEVIRTUAL && n.name=="adjustLightmapColors"){
            var tint=new List();tint.add(new Insn(Op.DUP));tint.add(code(row));m.instructions.insertBefore(n,tint);
          }
          if(mode=="depth" && op==Op.BIPUSH && n.operand==12){
            m.instructions.insertBefore(n,code(row));m.instructions.remove(n);
          }
          if(mode=="release" && op==Op.ILOAD && n.var==4)m.instructions.insert(n,code(row));
          if(mode=="leash" && op==Op.LDC && Number(n.cst)==10){
            m.instructions.insertBefore(n,code(row));m.instructions.remove(n);
          }
          if(mode=="return" && op>=Op.IRETURN && op<=Op.RETURN)m.instructions.insertBefore(n,code(row));
        }
        m.maxStack+=8;
        return m;
      }};
  }
  var result={};
  for(var i=0;i<rows.length;i++)result["power"+i]=patch(rows[i]);
  return result;
}
