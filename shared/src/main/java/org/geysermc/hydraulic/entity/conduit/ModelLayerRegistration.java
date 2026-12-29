package org.geysermc.hydraulic.entity.conduit;

import org.geysermc.conduit.Value;

/**
 * A model layer registration seen while scanning a mod.
 *
 * @param location the layer's location
 * @param definition what provides the layer definition
 */
public record ModelLayerRegistration(ModelLayerLocation location, Value definition) {
}
