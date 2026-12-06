package cn.mcyyt.sbedwarsitem.util;

import org.bukkit.entity.Sheep;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 给羊装上"攻击目标"的寻路 goal, 参考 ScreamingBedwars 的 TNTSheep 实现:
 * 1) 为羊注册 GENERIC_ATTACK_DAMAGE 属性(设为 0), 避免 1.12.2 近战攻击时 NPE
 * 2) 清掉默认 goalSelector 与 targetSelector 后装入 Float / MeleeAttack / RandomStroll / RandomLookaround
 * 3) MeleeAttack 速度倍率保持 1.2(由 GENERIC_MOVEMENT_SPEED 控制基础移速), 避免双重缩放导致几乎不动
 */
public final class SheepAi {

    private SheepAi() {
    }

    public static boolean install(Sheep sheep, double speedModifier) {
        try {
            Object handle = sheep.getClass().getMethod("getHandle").invoke(sheep);
            if (handle == null) {
                return false;
            }
            String pkg = handle.getClass().getName();
            int dot = pkg.lastIndexOf('.');
            if (dot < 0) {
                return false;
            }
            String nms = pkg.substring(0, dot + 1);

            // 1.12.2 的 EntitySheep 默认没有注册 ATTACK_DAMAGE 属性,
            // PathfinderGoalMeleeAttack 靠近玩家调用攻击时会触发 NPE, 必须先注册并置 0.
            ensureAttackDamageAttribute(handle, nms);

            Field goalField = findField(handle.getClass(), "goalSelector");
            if (goalField == null) {
                return false;
            }
            Object goalSelector = goalField.get(handle);
            if (goalSelector == null) {
                return false;
            }

            Method addGoal = findAddMethod(goalSelector.getClass());
            if (addGoal == null) {
                return false;
            }

            Class<?> insentientClass = Class.forName(nms + "EntityInsentient");
            Class<?> creatureClass = Class.forName(nms + "EntityCreature");

            clearGoals(goalSelector);
            Field targetField = findField(handle.getClass(), "targetSelector");
            if (targetField != null) {
                Object targetSelector = targetField.get(handle);
                if (targetSelector != null) {
                    clearGoals(targetSelector);
                }
            }

            // 浮水
            Class<?> floatGoal = Class.forName(nms + "PathfinderGoalFloat");
            addGoal.invoke(goalSelector, 0, floatGoal.getConstructor(insentientClass).newInstance(handle));

            // 近战追击(倍率参数作用于 GENERIC_MOVEMENT_SPEED, 设为 1.0~1.5 即可)
            double modifier = Math.max(0.8D, Math.min(2.0D, speedModifier));
            Class<?> meleeGoal = Class.forName(nms + "PathfinderGoalMeleeAttack");
            Constructor<?> meleeCtor = meleeGoal.getConstructor(creatureClass, double.class, boolean.class);
            Object melee = meleeCtor.newInstance(handle, modifier, true);
            addGoal.invoke(goalSelector, 1, melee);

            // 无目标时漫游 / 四处看
            Class<?> strollGoal = Class.forName(nms + "PathfinderGoalRandomStroll");
            addGoal.invoke(goalSelector, 2, strollGoal.getConstructor(creatureClass, double.class).newInstance(handle, 1.0D));

            Class<?> lookGoal = Class.forName(nms + "PathfinderGoalRandomLookaround");
            addGoal.invoke(goalSelector, 3, lookGoal.getConstructor(insentientClass).newInstance(handle));

            return true;
        } catch (Throwable throwable) {
            Util.debug("给 TNT 羊安装寻路 goal 失败, 改用速度推动兜底: " + throwable);
            return false;
        }
    }

    private static void ensureAttackDamageAttribute(Object handle, String nms) {
        try {
            Class<?> genericAttrClass = Class.forName(nms + "GenericAttributes");
            Class<?> iAttributeClass = Class.forName(nms + "IAttribute");
            Field attackDamageField = genericAttrClass.getField("ATTACK_DAMAGE");
            Object attackDamageAttr = attackDamageField.get(null);

            Method getAttrMap = handle.getClass().getMethod("getAttributeMap");
            Object attrMap = getAttrMap.invoke(handle);
            if (attrMap == null) {
                return;
            }
            // 先查是否已经注册: a(IAttribute)
            Object instance = null;
            try {
                Method getInstance = attrMap.getClass().getMethod("a", iAttributeClass);
                instance = getInstance.invoke(attrMap, attackDamageAttr);
            } catch (Throwable ignored) {
            }
            if (instance == null) {
                // 未注册则调用 b(IAttribute) 注册
                Method register = attrMap.getClass().getMethod("b", iAttributeClass);
                instance = register.invoke(attrMap, attackDamageAttr);
            }
            if (instance != null) {
                Method setValue = instance.getClass().getMethod("setValue", double.class);
                setValue.invoke(instance, 0.0D);
            }
        } catch (Throwable ignored) {
            // 不同版本方法名可能变化, 忽略即可
        }
    }

    private static void clearGoals(Object goalSelector) {
        try {
            for (Field field : goalSelector.getClass().getDeclaredFields()) {
                if (!java.util.Set.class.isAssignableFrom(field.getType())) {
                    continue;
                }
                field.setAccessible(true);
                Object value = field.get(goalSelector);
                if (value instanceof java.util.Set) {
                    ((java.util.Set<?>) value).clear();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static Method findAddMethod(Class<?> selectorClass) {
        for (Method method : selectorClass.getMethods()) {
            Class<?>[] params = method.getParameterTypes();
            if (params.length == 2 && params[0] == int.class) {
                return method;
            }
        }
        for (Method method : selectorClass.getDeclaredMethods()) {
            Class<?>[] params = method.getParameterTypes();
            if (params.length == 2 && params[0] == int.class) {
                method.setAccessible(true);
                return method;
            }
        }
        return null;
    }

    private static Field findField(Class<?> type, String name) {
        Class<?> current = type;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }
}
