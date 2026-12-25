package de.notapng.strength;

public record StrengthRules(int start, int min, int max) {

    public StrengthRules {
        max = Math.max(min, max);
        start = Math.clamp(start, min, max);
    }

    public int clamp(int value) {
        return Math.clamp(value, min, max);
    }

    public KillResult onKill(int victim, int killer) {
        // Nothing to take, nothing to gain
        if (victim <= min) {
            return new KillResult(victim, killer, false);
        }
        if (killer >= max) {
            return new KillResult(victim - 1, killer, true);
        }
        return new KillResult(victim - 1, killer + 1, false);
    }

    public int onNaturalDeath(int current) {
        return clamp(current - 1);
    }

    public boolean canConsume(int current) {
        return current < max;
    }

    public boolean canWithdraw(int current, int amount, boolean keepStart) {
        int floor = keepStart ? start : min;
        return amount > 0 && amount <= current - floor;
    }

    public record KillResult(int victim, int killer, boolean dropItem) {
    }
}
