package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.Survival_elements;
import dev.architectury.platform.Platform;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Optional bridge to Sodium's config model. Sodium is not a required
 * dependency, so neither its classes nor its API are linked at compile time.
 *
 * <p>The settings screen asks this class for a plain snapshot of Sodium's
 * pages/groups/options and renders them with normal SE widgets. Sodium keeps
 * owning the actual values and their storage; we only call its
 * {@code modifyValue} / {@code applyAllOptions} methods through reflection.</p>
 */
final class SodiumCompat {
    private static final String CONFIG_MANAGER =
            "net.caffeinemc.mods.sodium.client.config.ConfigManager";
    private static final String EXTERNAL_PAGE =
            "net.caffeinemc.mods.sodium.client.config.structure.ExternalPage";
    private static final String BOOLEAN_OPTION =
            "net.caffeinemc.mods.sodium.client.config.structure.BooleanOption";
    private static final String INTEGER_OPTION =
            "net.caffeinemc.mods.sodium.client.config.structure.IntegerOption";
    private static final String ENUM_OPTION =
            "net.caffeinemc.mods.sodium.client.config.structure.EnumOption";
    private static final String EXTERNAL_BUTTON_OPTION =
            "net.caffeinemc.mods.sodium.client.config.structure.ExternalButtonOption";
    private static final String STATEFUL_OPTION =
            "net.caffeinemc.mods.sodium.client.config.structure.StatefulOption";

    private static Boolean available;
    private static Class<?> externalPageClass;
    private static Class<?> booleanOptionClass;
    private static Class<?> integerOptionClass;
    private static Class<?> enumOptionClass;
    private static Class<?> externalButtonOptionClass;
    private static Class<?> statefulOptionClass;

    private SodiumCompat() {
    }

    static boolean available() {
        if (available == null) {
            available = Platform.isModLoaded("sodium") && resolveClasses();
        }
        return available;
    }

    private static boolean resolveClasses() {
        try {
            Class.forName(CONFIG_MANAGER);
            externalPageClass = Class.forName(EXTERNAL_PAGE);
            booleanOptionClass = Class.forName(BOOLEAN_OPTION);
            integerOptionClass = Class.forName(INTEGER_OPTION);
            enumOptionClass = Class.forName(ENUM_OPTION);
            externalButtonOptionClass = Class.forName(EXTERNAL_BUTTON_OPTION);
            statefulOptionClass = Class.forName(STATEFUL_OPTION);
            return true;
        } catch (ReflectiveOperationException | LinkageError error) {
            Survival_elements.LOGGER.warn("Could not resolve Sodium's settings classes", error);
            return false;
        }
    }

    static List<PageView> pages() {
        if (!available()) {
            return List.of();
        }
        Object config = config();
        if (config == null) {
            return List.of();
        }
        try {
            List<?> mods = (List<?>) invoke(config, "getModOptions");
            List<PageView> pages = new ArrayList<>();
            for (Object mod : mods) {
                String modId = String.valueOf(invoke(mod, "configId"));
                String modName = String.valueOf(invoke(mod, "name"));
                List<?> modPages = (List<?>) invoke(mod, "pages");
                for (Object page : modPages) {
                    pages.add(readPage(modId, modName, page));
                }
            }
            return pages;
        } catch (ReflectiveOperationException | RuntimeException error) {
            Survival_elements.LOGGER.warn("Could not read Sodium's settings pages", error);
            return List.of();
        }
    }

    private static PageView readPage(String modId, String modName, Object page)
            throws ReflectiveOperationException {
        Component name = (Component) invoke(page, "name");
        if (externalPageClass.isInstance(page)) {
            @SuppressWarnings("unchecked")
            Consumer<Screen> action = (Consumer<Screen>) invoke(page, "currentScreenConsumer");
            return new PageView(modId, modName, name, List.of(), action);
        }

        List<?> groups = (List<?>) invoke(page, "groups");
        List<GroupView> groupViews = new ArrayList<>();
        for (Object group : groups) {
            Component groupName = (Component) invoke(group, "name");
            List<?> options = (List<?>) invoke(group, "options");
            List<OptionView> optionViews = new ArrayList<>();
            for (Object option : options) {
                OptionView optionView = readOption(option);
                if (optionView != null) {
                    optionViews.add(optionView);
                }
            }
            groupViews.add(new GroupView(groupName, optionViews));
        }
        return new PageView(modId, modName, name, groupViews, null);
    }

    @Nullable
    private static OptionView readOption(Object option) throws ReflectiveOperationException {
        Component name = (Component) invoke(option, "getName");
        Component tooltip = (Component) invoke(option, "getTooltip");
        boolean enabled = (Boolean) invoke(option, "isEnabled");
        boolean hidden = statefulOptionClass.isInstance(option)
                && (Boolean) invoke(option, "shouldHideControl");
        if (hidden) {
            return null;
        }

        if (booleanOptionClass.isInstance(option)) {
            boolean value = (Boolean) invoke(option, "getValidatedValue");
            return OptionView.bool(option, name, tooltip, enabled, value);
        }
        if (integerOptionClass.isInstance(option)) {
            int value = (Integer) invoke(option, "getValidatedValue");
            Object validator = invoke(option, "getSteppedValidator");
            int min = validator == null ? 0 : (Integer) invoke(validator, "min");
            int max = validator == null ? 100 : (Integer) invoke(validator, "max");
            int step = validator == null ? 1 : (Integer) invoke(validator, "step");
            if (step <= 0) {
                step = 1;
            }
            return OptionView.integer(option, name, tooltip, enabled, value, min, max, step);
        }
        if (enumOptionClass.isInstance(option)) {
            Object current = invoke(option, "getValidatedValue");
            Class<?> enumClass = (Class<?>) invoke(option, "getEnumClass");
            List<Object> allowed = new ArrayList<>();
            Object[] constants = enumClass.getEnumConstants();
            if (constants != null) {
                for (Object constant : constants) {
                    if ((Boolean) invoke(option, "isValueAllowed", Enum.class, constant)) {
                        allowed.add(constant);
                    }
                }
            }
            int index = allowed.indexOf(current);
            return OptionView.enumeration(option, name, tooltip, enabled, allowed, index);
        }
        if (externalButtonOptionClass.isInstance(option)) {
            @SuppressWarnings("unchecked")
            Consumer<Screen> action = (Consumer<Screen>) invoke(option, "getCurrentScreenConsumer");
            return OptionView.action(option, name, tooltip, enabled, action);
        }
        return null;
    }

    static Component formatInteger(OptionView option, int value) {
        try {
            return (Component) invoke(option.handle(), "formatValue", int.class, value);
        } catch (ReflectiveOperationException | RuntimeException error) {
            return Component.literal(Integer.toString(value));
        }
    }

    static Component formatEnumeration(OptionView option, Object value) {
        try {
            return (Component) invoke(option.handle(), "getElementName", Enum.class, value);
        } catch (ReflectiveOperationException | RuntimeException error) {
            return Component.literal(String.valueOf(value));
        }
    }

    static void modify(OptionView option, Object value) {
        try {
            invoke(option.handle(), "modifyValue", Object.class, value);
        } catch (ReflectiveOperationException | RuntimeException error) {
            Survival_elements.LOGGER.warn("Could not change Sodium option {}", option.name().getString(), error);
        }
    }

    static void applyAll() {
        Object config = config();
        if (config == null) {
            return;
        }
        try {
            invoke(config, "applyAllOptions");
        } catch (ReflectiveOperationException | RuntimeException error) {
            Survival_elements.LOGGER.warn("Could not apply Sodium settings", error);
        }
    }

    @Nullable
    private static Object config() {
        try {
            Class<?> manager = Class.forName(CONFIG_MANAGER);
            Field field = manager.getField("CONFIG");
            return field.get(null);
        } catch (ReflectiveOperationException | LinkageError error) {
            Survival_elements.LOGGER.warn("Could not access Sodium's config", error);
            return null;
        }
    }

    private static Object invoke(Object target, String name, Class<?> parameterType, Object argument)
            throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(name, parameterType);
        return method.invoke(target, argument);
    }

    private static Object invoke(Object target, String name) throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(name);
        return method.invoke(target);
    }

    record PageView(String modId, String modName, Component name,
                    List<GroupView> groups, @Nullable Consumer<Screen> external) {
    }

    record GroupView(Component name, List<OptionView> options) {
    }

    static final class OptionView {
        static final int BOOLEAN = 0;
        static final int INTEGER = 1;
        static final int ENUM = 2;
        static final int ACTION = 3;

        private final Object handle;
        private final int kind;
        private final Component name;
        private final Component tooltip;
        private final boolean enabled;
        private final boolean booleanValue;
        private final List<Object> enumValues;
        private final int enumIndex;
        private final int integerValue;
        private final int integerMin;
        private final int integerMax;
        private final int integerStep;
        private final Consumer<Screen> action;

        private OptionView(Object handle, int kind, Component name, Component tooltip,
                           boolean enabled, boolean booleanValue, List<Object> enumValues,
                           int enumIndex, int integerValue, int integerMin, int integerMax,
                           int integerStep, Consumer<Screen> action) {
            this.handle = handle;
            this.kind = kind;
            this.name = name;
            this.tooltip = tooltip;
            this.enabled = enabled;
            this.booleanValue = booleanValue;
            this.enumValues = enumValues;
            this.enumIndex = enumIndex;
            this.integerValue = integerValue;
            this.integerMin = integerMin;
            this.integerMax = integerMax;
            this.integerStep = integerStep;
            this.action = action;
        }

        static OptionView bool(Object handle, Component name, Component tooltip,
                               boolean enabled, boolean value) {
            return new OptionView(handle, BOOLEAN, name, tooltip, enabled, value,
                    List.of(), -1, 0, 0, 0, 1, null);
        }

        static OptionView integer(Object handle, Component name, Component tooltip,
                                  boolean enabled, int value, int min, int max, int step) {
            return new OptionView(handle, INTEGER, name, tooltip, enabled, false,
                    List.of(), -1, value, min, max, step, null);
        }

        static OptionView enumeration(Object handle, Component name, Component tooltip,
                                      boolean enabled, List<Object> values, int index) {
            return new OptionView(handle, ENUM, name, tooltip, enabled, false,
                    List.copyOf(values), index, 0, 0, 0, 1, null);
        }

        static OptionView action(Object handle, Component name, Component tooltip,
                                 boolean enabled, Consumer<Screen> action) {
            return new OptionView(handle, ACTION, name, tooltip, enabled, false,
                    List.of(), -1, 0, 0, 0, 1, action);
        }

        Object handle() {
            return handle;
        }

        int kind() {
            return kind;
        }

        Component name() {
            return name;
        }

        @Nullable
        Component tooltip() {
            return tooltip;
        }

        boolean enabled() {
            return enabled;
        }

        boolean booleanValue() {
            return booleanValue;
        }

        List<Object> enumValues() {
            return enumValues;
        }

        int enumIndex() {
            return enumIndex;
        }

        int integerValue() {
            return integerValue;
        }

        int integerMin() {
            return integerMin;
        }

        int integerMax() {
            return integerMax;
        }

        int integerStep() {
            return integerStep;
        }

        @Nullable
        Consumer<Screen> action() {
            return action;
        }

        void toggleBoolean() {
            modify(this, !booleanValue);
            applyAll();
        }

        void cycleEnum() {
            if (enumValues.isEmpty()) {
                return;
            }
            Object next = enumValues.get((enumIndex + 1) % enumValues.size());
            modify(this, next);
            applyAll();
        }

        void setInteger(int value) {
            int snapped = integerMin
                    + Math.round((value - integerMin) / (float) integerStep) * integerStep;
            snapped = Math.clamp(snapped, integerMin, integerMax);
            modify(this, snapped);
        }
    }
}
