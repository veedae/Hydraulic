p='shared/src/main/java/org/geysermc/hydraulic/component/ComponentConverter.java'
s=open(p).read()
s=s.replace('''public class ComponentConverter {
''','''/**
 * Converts the components of Java items for Geyser. Values that Java allows but Geyser doesn't are changed
 * to the closest one it takes, as it would refuse the whole item otherwise.
 */
public class ComponentConverter {
    private static final int MAX_STACK_SIZE = 99;
    // Java allows zero for these, which has to be above it for Geyser
    private static final float MIN_CONSUME_SECONDS = 0.05f;
    private static final float MIN_MINING_SPEED = 0.001f;

''')
s=s.replace('''        addSimpleConversion(DataComponents.MAX_STACK_SIZE, JavaItemDataComponents.MAX_STACK_SIZE);
        addSimpleConversion(DataComponents.MAX_DAMAGE, JavaItemDataComponents.MAX_DAMAGE);
''','')
s=s.replace('''        addComponentConversion(DataComponents.FOOD,''','''        addComponentConversion(DataComponents.MAX_STACK_SIZE, (component, map, definition, options) -> {
            boolean damageable = map.getOrDefault(DataComponents.MAX_DAMAGE, 0) > 0;
            definition.component(JavaItemDataComponents.MAX_STACK_SIZE, damageable ? 1 : Math.clamp(component, 1, MAX_STACK_SIZE));
        });
        addComponentConversion(DataComponents.MAX_DAMAGE, (component, map, definition, options) -> {
            definition.component(JavaItemDataComponents.MAX_DAMAGE, Math.max(0, component));
        });
        addComponentConversion(DataComponents.FOOD,''',1)
s=s.replace('JavaFoodProperties.of(component.nutrition(), component.saturation(), component.canAlwaysEat())','JavaFoodProperties.of(Math.max(0, component.nutrition()), Math.max(0, component.saturation()), component.canAlwaysEat())')
s=s.replace('JavaConsumable.of(component.consumeSeconds(), animation)','JavaConsumable.of(Math.max(MIN_CONSUME_SECONDS, component.consumeSeconds()), animation)')
s=s.replace('.defaultMiningSpeed(component.defaultMiningSpeed());','.defaultMiningSpeed(Math.max(MIN_MINING_SPEED, component.defaultMiningSpeed()));')
a=s.index('            for (Tool.Rule toolRule'); b=s.index('            definition.component(\n                    JavaItemDataComponents.TOOL')
s=s[:a]+'''            // Rules that are only different in what drops are the same to Geyser, which refuses to have one twice
            Set<JavaTool.Rule> rules = new LinkedHashSet<>();
            for (Tool.Rule toolRule : component.rules()) {
                Holders blocks = toHolders(toolRule.blocks());
                if (toolRule.speed().isEmpty() || blocks == null) continue;

                rules.add(JavaTool.Rule.of(blocks, Math.max(MIN_MINING_SPEED, toolRule.speed().get())));
            }
            rules.forEach(toolProperties::rule);

'''+s[b:]
s=s.replace('JavaItemDataComponents.ENCHANTABLE, component.value()','JavaItemDataComponents.ENCHANTABLE, Math.max(0, component.value())')
a=s.index('            JavaRepairable.Builder repairableComponent'); b=s.index('        addComponentConversion(DataComponents.ATTRIBUTE_MODIFIERS')
s=s[:a]+'''            Holders items = toHolders(component.items());
            if (items != null) {
                definition.component(
                        JavaItemDataComponents.REPAIRABLE,
                        JavaRepairable.builder().items(items)
                );
            }
        });
'''+s[b:]
s=s.replace('options.protectionValue((int) component.compute(Attributes.ARMOR, 0, equippable.slot()));','options.protectionValue(Math.max(0, (int) component.compute(Attributes.ARMOR, 0, equippable.slot())));')
a=s.index('    private static Holders toHolders'); b=s.index('    @FunctionalInterface')
s=s[:a]+'''    @Nullable
    private static Holders toHolders(HolderSet<?> holderSet) {
        return holderSet.unwrap()
                .map(
                        tag -> Holders.ofTag(HydraulicKey.of(tag.location())),
                        holders -> holders.isEmpty() ? null : Holders.of(
                                holders.stream()
                                        .map(holder -> (Identifier) HydraulicKey.of(
                                                holder.unwrapKey().map(ResourceKey::identifier)
                                                        .orElseThrow()
                                        ))
                                        .toList()
                        )
                );
    }

'''+s[b:]
s=s.replace('import java.util.HashMap;\nimport java.util.Map;\nimport java.util.Optional;','import java.util.HashMap;\nimport java.util.LinkedHashSet;\nimport java.util.Map;\nimport java.util.Optional;\nimport java.util.Set;').replace('import org.geysermc.hydraulic.util.HydraulicKey;\n','import org.geysermc.hydraulic.util.HydraulicKey;\nimport org.jetbrains.annotations.Nullable;\n')
open(p,'w').write(s)
