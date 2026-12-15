package dev.funman.infinite.game.grave;

/** Shift-click pickup puts a grave item back only into the slot it came from, when that slot is empty. */
public final class GraveRestore {
    private GraveRestore() {}

    public static int restoredSlots(boolean[] playerEmpty, boolean[] graveHasItem) {
        int n = Math.min(playerEmpty.length, graveHasItem.length);
        int count = 0;
        for (int i = 0; i < n; i++) {
            if (playerEmpty[i] && graveHasItem[i]) {
                count++;
            }
        }
        return count;
    }

    public static boolean slotMoves(boolean playerEmpty, boolean graveHasItem) {
        return playerEmpty && graveHasItem;
    }
}
