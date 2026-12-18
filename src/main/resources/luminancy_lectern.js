function initializeCoreMod() {
    var API = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var Var = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var Call = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    // Keep the vanilla result and extend it only for a Librum, including after NBT reload.
    return {
        librumPresence: {
            target: {type: 'CLASS', name: 'net.minecraft.world.level.block.entity.LecternBlockEntity'},
            transformer: function (c) {
                for (var i = 0; i < c.methods.size(); i++) {
                    var m = c.methods.get(i);
                    if (m.desc != '()Z' || (m.name != 'hasBook' && m.name != API.mapMethod('m_59567_'))) continue;
                    var list = m.instructions.toArray();
                    for (var j = 0; j < list.length; j++) {
                        if (list[j].getOpcode() != Opcodes.IRETURN) continue;
                        m.instructions.insertBefore(list[j], new Var(Opcodes.ALOAD, 0));
                        m.instructions.insertBefore(list[j], new Call(Opcodes.INVOKESTATIC, 'dev/luminancy/LibrumLectern',
                            'hasBook', '(ZLnet/minecraft/world/level/block/entity/LecternBlockEntity;)Z', false));
                    }
                }
                return c;
            }
        }
    };
}
