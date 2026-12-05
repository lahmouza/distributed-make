package fr.ensimag.sysd.common;

/**
 * Interface marqueur : tout message qui traverse le réseau l'implémente.
 * application.conf associe ce type au sérialiseur Jackson CBOR de Pekko.
 */
public interface CborSerializable {
}
