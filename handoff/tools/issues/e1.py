import re
p='shared/src/main/java/org/geysermc/hydraulic/util/PackUtil.java'
s=open(p).read()
s=s.replace('''    /**
     * Gets the uuid of a mod's pack, from the mod's files and Hydraulic's, so it changes when either does.
''','''    /**
     * Gets the uuid of a mod's pack, from the mod's files and Hydraulic's, so it changes when either does.
     * Mods in the same jar share their files, so the mod's id is part of it too.
''')
s=s.replace('''        return combine(List.of(getModUUID(mod.roots()), HYDRAULIC_UUID.get()));
    }
''','''        return packUUID(mod, HYDRAULIC_UUID.get());
    }

    @NotNull
    static UUID packUUID(@NotNull ModInfo mod, @NotNull UUID hydraulic) {
        return combine(List.of(getModUUID(mod.roots()), UUID.nameUUIDFromBytes(mod.id().getBytes(StandardCharsets.UTF_8)), hydraulic));
    }
''')
open(p,'w').write(s)
