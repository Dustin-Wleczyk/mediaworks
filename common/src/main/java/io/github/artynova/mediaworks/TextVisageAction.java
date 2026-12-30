package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.casting.OperatorUtils;
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.Iota;
import net.minecraft.network.chat.Component;

import java.util.List;

record TextVisageAction(boolean bounded) implements ConstMediaAction {
    @Override public int getArgc() { return bounded ? 3 : 1; }

    @Override
    public List<Iota> execute(List<? extends Iota> arguments, CastingEnvironment env) {
        var args = List.copyOf(arguments);
        int width = bounded ? (int) Math.min(Integer.MAX_VALUE, Math.round(OperatorUtils.getPositiveDouble(args, 0, 3)))
                : VisageIota.UNBOUNDED;
        int height = bounded ? (int) Math.min(Integer.MAX_VALUE, Math.round(OperatorUtils.getPositiveDouble(args, 1, 3)))
                : VisageIota.UNBOUNDED;
        var source = args.getLast();
        Component text = VisageText.Provider.INSTANCE.capture(source);
        return List.of(new VisageIota(text == null ? source.display() : text, width, height));
    }
}
