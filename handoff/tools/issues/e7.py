p='shared/src/main/java/org/geysermc/hydraulic/block/BlockPackModule.java'
s=open(p).read()
s=s.replace('''    private static final TransformationComponent NOT_ROTATED''','''    private static final int MAX_LIGHT = 15;
    private static final TransformationComponent NOT_ROTATED''')
s=s.replace('''            Identifier blockLocation = BuiltInRegistries.BLOCK.getKey(block);
            try {
                this.visuals.put(block, converter.convert(block, definitions.get(blockLocation.toString())));
            } catch (Exception e) {
                context.logger().error("Failed to convert the models of block {}", blockLocation, e);
                this.visuals.put(block, converter.convert(block, null));
            }
        }

        for (Item item : context.registryValues(BuiltInRegistries.ITEM)) {
            convertItem(context, converter, item);
        }
    }
''','''            StateDefinition definition = definitions.get(BuiltInRegistries.BLOCK.getKey(block).toString());
            if (!this.convertBlock(context, converter, block, definition) && definition != null) {
                this.convertBlock(context, converter, block, null);
            }
        }

        for (Item item : context.registryValues(BuiltInRegistries.ITEM)) {
            try {
                convertItem(context, converter, item);
            } catch (Exception | LinkageError e) {
                context.logger().error("Failed to convert the models of item {}", BuiltInRegistries.ITEM.getKey(item), e);
            }
        }
    }

    private boolean convertBlock(@NotNull PackPreProcessContext<BlockPackModule> context, @NotNull BlockModelConverter converter,
                                 @NotNull Block block, @Nullable StateDefinition definition) {
        try {
            this.visuals.put(block, converter.convert(block, definition));
            return true;
        } catch (Exception | LinkageError e) {
            context.logger().error("Failed to convert the models of block {}", BuiltInRegistries.BLOCK.getKey(block), e);
            return false;
        }
    }
''')
s=s.replace('''                registerBlock(context.event(), block);
            } catch (Exception e) {''','''                registerBlock(context.event(), block);
            } catch (Exception | LinkageError e) {''')
s=s.replace('''                registerItemBlock(context.event(), item, identifier);
            } catch (Exception e) {''','''                registerItemBlock(context.event(), item, identifier);
            } catch (Exception | LinkageError e) {''')
s=s.replace('''StateValues.of(block, BlockState::getLightEmission)''','''StateValues.of(block, state -> Math.clamp(state.getLightEmission(), 0, MAX_LIGHT))''')
s=s.replace('''StateValues.of(block, state -> state.trySetValue(BlockStateProperties.WATERLOGGED, false).getLightDampening())''','''StateValues.of(block, state -> Math.clamp(state.trySetValue(BlockStateProperties.WATERLOGGED, false).getLightDampening(), 0, MAX_LIGHT))''')
open(p,'w').write(s)
p='shared/src/main/java/org/geysermc/hydraulic/item/ItemPackModule.java'
s=open(p).read()
a=s.index('        for (Item item : context.registryValues(BuiltInRegistries.ITEM)) {\n            Identifier itemLocation'); b=s.index('    private void postProcess')
s=s[:a]+'''        for (Item item : context.registryValues(BuiltInRegistries.ITEM)) {
            try {
                this.findIcon(context, assets, item, logListener);
            } catch (Exception | LinkageError e) {
                context.logger().error("Failed to read the models of item {}", BuiltInRegistries.ITEM.getKey(item), e);
            }
        }
    }

    private void findIcon(@NotNull PackPreProcessContext<ItemPackModule> context, @NotNull ModAssets assets, @NotNull Item item, @NotNull PackLogListener logListener) {
        List<Model> models = ItemModels.inInventory(assets, item).stream()
                .map(reference -> assets.model(reference.model()))
                .filter(Objects::nonNull)
                .toList();
        if (models.stream().anyMatch(model -> PackUtil.modelParents(assets, model).contains(Model.ITEM_HANDHELD))) {
            this.handheldItems.add(item);
        }

        // Everything else is shown as a block, see BlockPackModule
        ItemIcon icon = ItemIcon.of(assets, item, logListener);
        if (icon != null) {
            this.icons.put(item, icon);
        } else if (models.isEmpty() && !(item instanceof BlockItem)) {
            context.logger().warn("Item {} has no models, skipping its icon", BuiltInRegistries.ITEM.getKey(item));
        }
    }

'''+s[b:]
s=s.replace('''            Identifier itemLocation = BuiltInRegistries.ITEM.getKey(item);
            String path = icon.addTo(bedrockPack, assets, context.mod(), itemLocation);
            if (path == null) {
                context.logger().warn("Could not find any texture for the icon of {}", itemLocation);
                continue;
            }

            bedrockPack.addItemTexture(itemLocation.toString(), path);
''','''            Identifier itemLocation = BuiltInRegistries.ITEM.getKey(item);
            try {
                String path = icon.addTo(bedrockPack, assets, context.mod(), itemLocation);
                if (path == null) {
                    context.logger().warn("Could not find any texture for the icon of {}", itemLocation);
                    continue;
                }

                bedrockPack.addItemTexture(itemLocation.toString(), path);
            } catch (RuntimeException e) {
                context.logger().error("Failed to add the icon of {}", itemLocation, e);
            }
''')
s=s.replace('''            } catch (Exception e) {
                context.logger().error("Unable to register''','''            } catch (Exception | LinkageError e) {
                context.logger().error("Unable to register''')
open(p,'w').write(s)
