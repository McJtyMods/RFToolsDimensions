function initializeCoreMod() {
    var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var biomeSource = 'net/minecraft/world/level/biome/BiomeSource';
    var structureState = 'net/minecraft/world/level/chunk/ChunkGeneratorStructureState';
    var structure = 'net/minecraft/world/level/levelgen/structure/Structure';
    var generationContext = 'L' + structure + '$GenerationContext;';

    return {
        'dimletStructurePlacements': {
            'target': {
                'type': 'METHOD',
                'class': structureState.replace(/\//g, '.'),
                'methodName': ASMAPI.mapMethod('m_255138_'),
                'methodDesc': '()V'
            },
            'transformer': function (method) {
                var possibleBiomes = ASMAPI.findFirstMethodCall(method, ASMAPI.MethodType.VIRTUAL,
                    biomeSource, ASMAPI.mapMethod('m_207840_'), '()Ljava/util/Set;');
                var placementBiomes = new InsnList();
                placementBiomes.add(new VarInsnNode(Opcodes.ALOAD, 0));
                placementBiomes.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    'mcjty/rftoolsdim/dimension/terraintypes/DimletStructureState', 'placementBiomes',
                    '(Ljava/util/Set;L' + structureState + ';)Ljava/util/Set;', false));
                method.instructions.insert(possibleBiomes, placementBiomes);
                return method;
            }
        },
        'dimletStructureGeneration': {
            'target': {
                'type': 'METHOD',
                'class': structure.replace(/\//g, '.'),
                'methodName': ASMAPI.mapMethod('m_262864_'),
                'methodDesc': '(' + generationContext + ')Ljava/util/Optional;'
            },
            'transformer': function (method) {
                var context = new InsnList();
                context.add(new VarInsnNode(Opcodes.ALOAD, 0));
                context.add(new VarInsnNode(Opcodes.ALOAD, 1));
                context.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    'mcjty/rftoolsdim/dimension/terraintypes/RFToolsChunkGenerator', 'allowDimletStructureBiome',
                    '(L' + structure + ';' + generationContext + ')' + generationContext, false));
                context.add(new VarInsnNode(Opcodes.ASTORE, 1));
                method.instructions.insert(context);
                return method;
            }
        }
    };
}
