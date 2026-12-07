package net.modfest.fireblanket.util;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.modfest.fireblanket.mixin.accessor.CommandBoxAccessor;
import net.modfest.fireblanket.mixin.gamemode_selection.MixinSelectionScreen;

public class CanSwitchGameMode {
	/**
	 * By default, minecraft checks the permission level to see if a player can
	 * switch game modes using the quick-switcher. This is a more advanced check
	 * that looks at if the client can use the gamemode command.
	 * <p>
	 * This is useful when using player-roles as that can be used to
	 * give /gamemode without giving the whole permission level
	 * @see MixinSelectionScreen
	 */
	@SuppressWarnings("unchecked")
	public static boolean canSwitchGameMode(LocalPlayer player) {
		var suggestions =  player.connection.commandSuggestions();
		var dispatcher = ((CommandBoxAccessor<SuggestionContext>) suggestions).getDispatcher();
		return dispatcher.getRoot().getChild("gamemode") != null;
	}
}
