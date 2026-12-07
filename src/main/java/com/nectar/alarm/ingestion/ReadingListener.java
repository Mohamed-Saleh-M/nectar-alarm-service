package com.nectar.alarm.ingestion;

import com.nectar.alarm.asset.Asset;
import com.nectar.alarm.asset.Reading;

/**
 * Synchronous callback invoked inside the ingestion transaction whenever a normalised reading is stored.
 */
public interface ReadingListener {

    void onReadingStored(Asset asset, Reading reading);
}
