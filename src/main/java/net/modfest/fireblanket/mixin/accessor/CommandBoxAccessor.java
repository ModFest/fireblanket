package net.modfest.fireblanket.mixin.accessor;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.commands.CommandBox;
import net.minecraft.commands.ParseContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin(CommandBox.class)
public interface CommandBoxAccessor<C extends ParseContext> {
	@Accessor CommandDispatcher<C> getDispatcher();
}
