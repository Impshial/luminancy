function initializeCoreMod() {
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    // Item.verifyTagAfterLoad only receives the nested tag. An empty tag still prevents
    // merging with crafted items, so migrate the complete stack once when it is read.
    return {
        loadPackedOptic: {
            target: {type: 'METHOD', class: 'net.minecraft.world.item.ItemStack',
                     methodName: '<init>', methodDesc: '(Lnet/minecraft/nbt/CompoundTag;)V'},
            transformer: function (method) {
                var migration = new InsnList();
                migration.add(new VarInsnNode(Opcodes.ALOAD, 1));
                migration.add(new MethodInsnNode(Opcodes.INVOKESTATIC, 'dev/luminancy/FuelPieceItem',
                    'migrate', '(Lnet/minecraft/nbt/CompoundTag;)V', false));
                method.instructions.insert(migration);
                var instructions = method.instructions.toArray();
                for (var i = 0; i < instructions.length; i++) {
                    if (instructions[i].getOpcode() !== Opcodes.RETURN) continue;
                    var hook = new InsnList();
                    hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, 'dev/luminancy/OpticMountItem',
                        'normalizePackedStack', '(Lnet/minecraft/world/item/ItemStack;)V', false));
                    method.instructions.insertBefore(instructions[i], hook);
                }
                return method;
            }
        }
    };
}
