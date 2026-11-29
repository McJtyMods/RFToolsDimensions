function initializeCoreMod() {
    var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnNode = Java.type('org.objectweb.asm.tree.InsnNode');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var JumpInsnNode = Java.type('org.objectweb.asm.tree.JumpInsnNode');
    var LabelNode = Java.type('org.objectweb.asm.tree.LabelNode');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');

    return {
        'dimensionWeather': {
            'target': {
                'type': 'METHOD',
                'class': 'net.minecraft.server.level.ServerLevel',
                'methodName': ASMAPI.mapMethod('m_184096_'),
                'methodDesc': '()V'
            },
            'transformer': function (method) {
                var vanilla = new LabelNode();
                var weather = new InsnList();
                weather.add(new VarInsnNode(Opcodes.ALOAD, 0));
                weather.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    'mcjty/rftoolsdim/dimension/additional/DimensionWeather', 'tick',
                    '(Lnet/minecraft/server/level/ServerLevel;)Z', false));
                weather.add(new JumpInsnNode(Opcodes.IFEQ, vanilla));
                weather.add(new InsnNode(Opcodes.RETURN));
                weather.add(vanilla);
                method.instructions.insert(weather);
                return method;
            }
        }
    };
}
