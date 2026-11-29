function initializeCoreMod() {
    var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var FieldNode = Java.type('org.objectweb.asm.tree.FieldNode');
    var FieldInsnNode = Java.type('org.objectweb.asm.tree.FieldInsnNode');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var generator = 'net/minecraft/world/level/chunk/ChunkGenerator';
    var hook = 'mcjty/rftoolsdim/dimension/terraintypes/RFToolsChunkGenerator';
    var seedField = 'rftoolsdim$seed';
    var boxedLong = 'Ljava/lang/Long;';

    return {
        'dimensionSeed': {
            'target': {
                'type': 'CLASS',
                'name': 'net.minecraft.server.level.ServerLevel'
            },
            'transformer': function (level) {
                var constructorPatched = false;
                var seedPatched = false;
                var methods = level.methods.iterator();
                while (methods.hasNext()) {
                    var method = methods.next();
                    if (method.name === '<init>') {
                        // Capture the generator before ServerChunkCache creates noise and structure state.
                        for (var insn = method.instructions.getFirst(); insn !== null; insn = insn.getNext()) {
                            if (insn.getOpcode() === Opcodes.INVOKEVIRTUAL &&
                                insn.owner === 'net/minecraft/world/level/dimension/LevelStem' &&
                                insn.desc === '()L' + generator + ';') {
                                var store = insn.getNext();
                                if (store.getOpcode() !== Opcodes.ASTORE) {
                                    throw new Error('Expected ServerLevel to store its chunk generator');
                                }
                                var setup = new InsnList();
                                setup.add(new VarInsnNode(Opcodes.ALOAD, 0));
                                setup.add(new VarInsnNode(Opcodes.ALOAD, 0));
                                setup.add(new VarInsnNode(Opcodes.ALOAD, store.var));
                                setup.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook, 'initializeLevelSeed',
                                    '(L' + level.name + ';L' + generator + ';)' + boxedLong, false));
                                setup.add(new FieldInsnNode(Opcodes.PUTFIELD, level.name, seedField, boxedLong));
                                method.instructions.insert(store, setup);
                                constructorPatched = true;
                                break;
                            }
                        }
                    }
                    if ((method.name === ASMAPI.mapMethod('m_7328_') || method.name === 'getSeed') && method.desc === '()J') {
                        for (var insn = method.instructions.getFirst(); insn !== null; insn = insn.getNext()) {
                            if (insn.getOpcode() === Opcodes.LRETURN) {
                                var resolve = new InsnList();
                                resolve.add(new VarInsnNode(Opcodes.ALOAD, 0));
                                resolve.add(new FieldInsnNode(Opcodes.GETFIELD, level.name, seedField, boxedLong));
                                resolve.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook, 'resolveLevelSeed',
                                    '(J' + boxedLong + ')J', false));
                                method.instructions.insertBefore(insn, resolve);
                                seedPatched = true;
                            }
                        }
                    }
                }
                if (!constructorPatched || !seedPatched) {
                    throw new Error('Could not apply the RFToolsDimensions ServerLevel seed hooks');
                }
                level.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, seedField, boxedLong, null, null));
                return level;
            }
        }
    };
}
