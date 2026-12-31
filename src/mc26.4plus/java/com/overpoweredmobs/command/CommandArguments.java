package com.overpoweredmobs.command;

import com.mojang.brigadier.arguments.ArgumentType;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.StringArgument;

// Since 26.4, command tree serialization requires Minecraft's wrappers for Brigadier arguments.
final class CommandArguments {
    private CommandArguments() {}

    static ArgumentType<String> word() {
        return StringArgument.word();
    }

    static ArgumentType<Double> doubleArg(double min, double max) {
        return DoubleArgument.doubleArg(min, max);
    }
}
