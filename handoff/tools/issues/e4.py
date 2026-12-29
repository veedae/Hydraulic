p='shared/src/main/java/org/geysermc/hydraulic/pack/PackListener.java'
s=open(p).read()
s=s.replace('Map<String, Pair<ModInfo, Path>> packsToLoad = new HashMap<>();','Map<String, Pair<ModInfo, Path>> packsToLoad = new LinkedHashMap<>();').replace('import java.util.HashMap;\nimport java.util.List;','import java.util.LinkedHashMap;\nimport java.util.List;')
s=s.replace('''                event.register(ResourcePack.create(PackCodec.path(packPath)), PriorityOption.NORMAL);
            }
        }
''','''                register(event, mod, packPath);
            }
        }
''')
a=s.index('        List<CompletableFuture<Void>> futures'); b=s.index('        LOGGER.info("Converted {} packs')
s=s[:a]+'''        Map<String, CompletableFuture<Boolean>> conversions = new LinkedHashMap<>();
        packsToLoad.forEach((id, pack) -> conversions.put(id, CompletableFuture.supplyAsync(() -> this.convert(pack.getLeft(), pack.getRight()), THREAD_POOL)));

        // Geyser's list of packs isn't made for several threads, so they are registered on this one
        conversions.forEach((id, conversion) -> {
            if (conversion.join()) {
                register(event, packsToLoad.get(id).getLeft(), packsToLoad.get(id).getRight());
            }
        });

'''+s[b:]
s=s.replace('''    /**
     * Checks if the pack needs''','''    private boolean convert(ModInfo mod, Path packPath) {
        LOGGER.info("Converting pack for mod {}", mod.id());
        try {
            return this.manager.createPack(mod, packPath);
        } catch (Throwable t) {
            LOGGER.error("Failed to convert pack for mod {}", mod.id(), t);
            return false;
        }
    }

    private static void register(GeyserDefineResourcePacksEvent event, ModInfo mod, Path packPath) {
        try {
            event.register(ResourcePack.create(PackCodec.path(packPath)), PriorityOption.NORMAL);
        } catch (RuntimeException e) {
            // One pack Geyser refuses shouldn't cost the other mods theirs
            LOGGER.error("Failed to register the pack of mod {}", mod.id(), e);
        }
    }

    /**
     * Checks if the pack needs''',1)
s=s.replace('import java.util.ArrayList;\n','').replace('import java.util.List;\n','')
open(p,'w').write(s)
