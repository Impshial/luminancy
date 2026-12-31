// Forge 47 has no ingredient hook for the recipe book's two unused-item filters.
// Counting and lookup leave the actual move and all crafting to vanilla.
function initializeCoreMod() {
    var Op = Java.type('org.objectweb.asm.Opcodes');
    var List = Java.type('org.objectweb.asm.tree.InsnList');
    var Var = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var Call = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var Jump = Java.type('org.objectweb.asm.tree.JumpInsnNode');
    var Label = Java.type('org.objectweb.asm.tree.LabelNode');
    var Insn = Java.type('org.objectweb.asm.tree.InsnNode');
    var hook = 'dev/luminancy/MortarItem';
    var stack = 'Lnet/minecraft/world/item/ItemStack;';
    return {
        countMortar: {
            target: {type:'METHOD', class:'net.minecraft.world.entity.player.StackedContents',
                methodName:'m_36466_', methodDesc:'('+stack+')V'},
            transformer: function(m) {
                var code = new List(), vanilla = new Label();
                code.add(new Var(Op.ALOAD,0));
                code.add(new Var(Op.ALOAD,1));
                code.add(new Call(Op.INVOKESTATIC,hook,'accountForBook',
                    '(Lnet/minecraft/world/entity/player/StackedContents;'+stack+')Z',false));
                code.add(new Jump(Op.IFEQ,vanilla));
                code.add(new Insn(Op.RETURN));
                code.add(vanilla);
                m.instructions.insert(code);
                return m;
            }
        },
        findMortar: {
            target: {type:'METHOD', class:'net.minecraft.world.entity.player.Inventory',
                methodName:'m_36043_', methodDesc:'('+stack+')I'},
            transformer: function(m) {
                var nodes = m.instructions.toArray();
                for (var i=0; i<nodes.length; i++) {
                    if (nodes[i].getOpcode() != Op.IRETURN) continue;
                    var code = new List();
                    code.add(new Var(Op.ALOAD,0));
                    code.add(new Var(Op.ALOAD,1));
                    code.add(new Call(Op.INVOKESTATIC,hook,'findForBook',
                        '(ILnet/minecraft/world/entity/player/Inventory;'+stack+')I',false));
                    m.instructions.insertBefore(nodes[i],code);
                }
                return m;
            }
        }
    };
}
