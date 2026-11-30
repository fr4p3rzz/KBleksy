package it.keybeeproject.keybee.feature.clipboard;

import it.keybeeproject.keybee.R;

public enum ClipboardAction {
    CUT((char) -119, android.R.id.cut, R.drawable.ic_clipboard_cut),
    SELECT_ALL((char) -120, android.R.id.selectAll, R.drawable.ic_clipboard_select_all),
    PASTE((char) -121, android.R.id.paste, R.drawable.ic_clipboard_paste),
    COPY((char) -122, android.R.id.copy, R.drawable.ic_clipboard_copy);

    private static final ClipboardAction[] ALL_ACTIONS = values();

    private final char keyCode;
    private final int actionId;
    private final int iconRes;

    ClipboardAction(char keyCode, int actionId, int iconRes) {
        this.keyCode = keyCode;
        this.actionId = actionId;
        this.iconRes = iconRes;
    }

    public char getKeyCode() {
        return keyCode;
    }

    public int getActionId() {
        return actionId;
    }

    public int getIconRes() {
        return iconRes;
    }

    public static ClipboardAction fromKeyCode(char keyCode) {
        for (ClipboardAction action : ALL_ACTIONS) {
            if (action.keyCode == keyCode) {
                return action;
            }
        }
        return null;
    }
}
