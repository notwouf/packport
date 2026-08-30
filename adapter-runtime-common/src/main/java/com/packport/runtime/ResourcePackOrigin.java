package com.packport.runtime;

/** Identifies whether a pack is an ordinary client pack or a Packport result. */
public enum ResourcePackOrigin {
    /** Leave the client in charge of its normal compatibility evaluation. */
    ORDINARY,
    /** A Packport-adapted pack whose target compatibility is supplied by Packport. */
    PACKPORT_ADAPTED
}
