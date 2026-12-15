function initializeCoreMod() {
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var Var = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var Call = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var API = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var vc = 'Lcom/mojang/blaze3d/vertex/VertexConsumer;';
    var pos = 'Lnet/minecraft/core/BlockPos;';
    var state = 'Lnet/minecraft/world/level/block/state/BlockState;';
    function named(m, name, srg) { return m.name == name || m.name == API.mapMethod(srg); }
    function wrap(m, consumer, position) {
        var code = new InsnList();
        code.add(new Var(Opcodes.ALOAD, consumer));
        code.add(new Var(Opcodes.ALOAD, position));
        code.add(new Call(Opcodes.INVOKESTATIC, 'dev/luminancy/client/light/TerrainLight', 'wrap', '('+vc+pos+')'+vc, false));
        code.add(new Var(Opcodes.ASTORE, consumer));
        m.instructions.insert(code);
    }
    var model='dev/luminancy/client/light/ModelLight';
    var buffers='Lnet/minecraft/client/renderer/MultiBufferSource;';
    var field=Java.type('org.objectweb.asm.tree.FieldInsnNode');
    var insn=Java.type('org.objectweb.asm.tree.InsnNode');
    function context(on){
        var code=new InsnList();code.add(new insn(on?Opcodes.ICONST_1:Opcodes.ICONST_0));
        code.add(new field(Opcodes.PUTSTATIC,model,'worldPass','Z'));return code;
    }
    function modelHook(className,srg,kind,arg,desc,extra){
        return {target:{type:'CLASS',name:className},transformer:function(c){
            for(var i=0;i<c.methods.size();i++){
                var m=c.methods.get(i);if(!named(m,'render',srg)||m.desc.indexOf(desc)<0)continue;
                var code=new InsnList();code.add(new Var(Opcodes.ALOAD,arg));code.add(new Var(Opcodes.ALOAD,kind=='particle'?0:1));
                if(extra)code.add(new Var(Opcodes.FLOAD,9));
                var output=kind=='particle'?vc:buffers;
                code.add(new Call(Opcodes.INVOKESTATIC,model,kind,'('+output+desc+(extra?'F':'')+')'+output,false));
                code.add(new Var(Opcodes.ASTORE,arg));m.instructions.insert(code);
            }return c;
        }};
    }
    return {
        worldModels:{target:{type:'CLASS',name:'net.minecraft.client.renderer.LevelRenderer'},transformer:function(c){
            for(var i=0;i<c.methods.size();i++){
                var m=c.methods.get(i);if(!named(m,'renderLevel','m_109599_'))continue;
                var list=m.instructions.toArray();for(var j=0;j<list.length;j++)if(list[j].getOpcode()==Opcodes.RETURN)m.instructions.insertBefore(list[j],context(false));
                m.instructions.insert(context(true));
            }return c;
        }},
        entities:modelHook('net.minecraft.client.renderer.entity.EntityRenderDispatcher','m_114384_','entity',11,'Lnet/minecraft/world/entity/Entity;',true),
        blockEntities:modelHook('net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher','m_112267_','block',4,'Lnet/minecraft/world/level/block/entity/BlockEntity;',false),
        particles:{target:{type:'CLASS',name:'net.minecraft.client.particle.SingleQuadParticle'},transformer:function(c){
            for(var i=0;i<c.methods.size();i++){
                var m=c.methods.get(i);if(!named(m,'render','m_5744_'))continue;
                var code=new InsnList();code.add(new Var(Opcodes.ALOAD,1));code.add(new Var(Opcodes.ALOAD,0));
                code.add(new Call(Opcodes.INVOKESTATIC,model,'particle','('+vc+'Lnet/minecraft/client/particle/Particle;)'+vc,false));
                code.add(new Var(Opcodes.ASTORE,1));m.instructions.insert(code);
            }return c;
        }},
        terrain: {target: {type:'CLASS', name:'net.minecraft.client.renderer.block.BlockRenderDispatcher'}, transformer: function(c) {
            for (var i=0;i<c.methods.size();i++) {
                var m=c.methods.get(i);
                if (m.name=='renderBatched' && m.desc.indexOf('ModelData;')>=0) wrap(m,5,2);
                if (named(m,'renderLiquid','m_234363_')) wrap(m,3,1);
            }
            return c;
        }},
        terrainUpdates: {target:{type:'CLASS',name:'net.minecraft.client.multiplayer.ClientLevel'}, transformer:function(c) {
            for (var i=0;i<c.methods.size();i++) {
                var m=c.methods.get(i);
                if (!named(m,'setBlocksDirty','m_6550_')) continue;
                var code=new InsnList();
                for(var v=0;v<4;v++) code.add(new Var(Opcodes.ALOAD,v));
                code.add(new Call(Opcodes.INVOKESTATIC,'dev/luminancy/client/light/ClientLighting','changed',
                  '(Lnet/minecraft/client/multiplayer/ClientLevel;'+pos+state+state+')V',false));
                m.instructions.insert(code);
            }
            return c;
        }}
    };
}
