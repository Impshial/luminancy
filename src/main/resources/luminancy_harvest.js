function initializeCoreMod() {
    var API = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Op = Java.type('org.objectweb.asm.Opcodes');
    var Var = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var Call = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var hooks = 'dev/luminancy/ImbuedMining';
    var block = 'net/minecraft/world/level/block/Block';
    var drops = '(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;' +
        'Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;' +
        'Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;';
    // Forge 47 has a cancellable pre-break event, but no matching post-harvest event.
    // Preserve the virtual call (including mod overrides) inside a scoped Java hook.
    return {
        harvest: {
            target: {type:'METHOD', class:'net.minecraft.server.level.ServerPlayerGameMode',
                methodName:'m_9280_', methodDesc:'(Lnet/minecraft/core/BlockPos;)Z'},
            transformer: function(m) {
                var code=m.instructions.toArray();
                for (var i=0; i<code.length; i++) {
                    var n=code[i];
                    if (n.getOpcode()!=Op.INVOKEVIRTUAL || n.owner!=block ||
                        (n.name!='playerDestroy' && n.name!=API.mapMethod('m_6240_'))) continue;
                    m.instructions.set(n,new Call(Op.INVOKESTATIC,hooks,'harvest','(L'+block+';'+n.desc.substring(1),false));
                    break;
                }
                return m;
            }
        },
        postLoot: {
            target: {type:'METHOD', class:'net.minecraft.world.level.block.Block',
                methodName:'m_49874_', methodDesc:drops},
            transformer: function(m) {
                var code=m.instructions.toArray();
                for (var i=0; i<code.length; i++) {
                    if (code[i].getOpcode()!=Op.ARETURN) continue;
                    for (var slot=0; slot<6; slot++) m.instructions.insertBefore(code[i],new Var(Op.ALOAD,slot));
                    m.instructions.insertBefore(code[i],new Call(Op.INVOKESTATIC,hooks,'convert',
                        '(Ljava/util/List;'+drops.substring(1),false));
                }
                return m;
            }
        }
    };
}
