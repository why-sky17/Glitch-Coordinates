package com.corne.coordglitch.mixin;

import com.corne.coordglitch.GlitchText;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

/**
 * The one funnel for drawn text. {@code GuiTextRenderState} (all GUI and HUD text, F3, chat),
 * {@code NameTagFeatureRenderer} and {@code TextFeatureRenderer} (world text) all end in
 * {@code Font.prepareText}, which feeds characters into a {@code PreparedTextBuilder}. These
 * wrap that feed with one that glitches coordinates. Widths are measured elsewhere
 * ({@code Font.width}) from the real text, and the glitched text has the same width.
 *
 * {@code @WrapOperation}, not {@code @Redirect}: wrappers from several mods chain, while two
 * redirects of one call crash the game at load.
 */
@Mixin(value = Font.class, remap = false)
public abstract class FontMixin {

	@WrapOperation(method = {
			"prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;",
			"prepare8xTextOutline(Lnet/minecraft/util/FormattedCharSequence;FFI)Lnet/minecraft/client/gui/Font$PreparedText;"
	}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/util/FormattedCharSequence;accept(Lnet/minecraft/util/FormattedCharSink;)Z"))
	private boolean coordglitch$sequence(FormattedCharSequence seq, FormattedCharSink sink, Operation<Boolean> original) {
		return GlitchText.accept(s -> original.call(seq, s), sink);
	}

	@WrapOperation(method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/util/StringDecomposer;iterateFormatted(Ljava/lang/String;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z"))
	private boolean coordglitch$string(String text, Style style, FormattedCharSink sink, Operation<Boolean> original) {
		return GlitchText.accept(s -> original.call(text, style, s), sink);
	}
}
