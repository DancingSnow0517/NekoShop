package cn.dancingsnow.nekoshop.economy;

import net.minecraft.nbt.CompoundTag;

public final class LimitRecord {
    private int usedCount;
    private long windowStartEpochSec;
    private long windowStartMcDay;
    private long lastUsedEpochSec;

    public LimitRecord() {
        this(0, 0L, -1L, 0L);
    }

    public LimitRecord(int usedCount, long windowStartEpochSec, long windowStartMcDay, long lastUsedEpochSec) {
        this.usedCount = usedCount;
        this.windowStartEpochSec = windowStartEpochSec;
        this.windowStartMcDay = windowStartMcDay;
        this.lastUsedEpochSec = lastUsedEpochSec;
    }

    public int getUsedCount() {
        return usedCount;
    }

    public void setUsedCount(int usedCount) {
        this.usedCount = Math.max(0, usedCount);
    }

    public long getWindowStartEpochSec() {
        return windowStartEpochSec;
    }

    public void setWindowStartEpochSec(long windowStartEpochSec) {
        this.windowStartEpochSec = windowStartEpochSec;
    }

    public long getWindowStartMcDay() {
        return windowStartMcDay;
    }

    public void setWindowStartMcDay(long windowStartMcDay) {
        this.windowStartMcDay = windowStartMcDay;
    }

    public long getLastUsedEpochSec() {
        return lastUsedEpochSec;
    }

    public void setLastUsedEpochSec(long lastUsedEpochSec) {
        this.lastUsedEpochSec = lastUsedEpochSec;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Used", usedCount);
        tag.putLong("WinEpoch", windowStartEpochSec);
        tag.putLong("WinMcDay", windowStartMcDay);
        tag.putLong("LastUsed", lastUsedEpochSec);
        return tag;
    }

    public static LimitRecord load(CompoundTag tag) {
        return new LimitRecord(
                tag.getInt("Used"),
                tag.getLong("WinEpoch"),
                tag.contains("WinMcDay") ? tag.getLong("WinMcDay") : -1L,
                tag.getLong("LastUsed")
        );
    }
}
