package com.overpoweredmobs.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

final class CommandArguments {
    private CommandArguments() {}

    static ArgumentType<String> word() {
        return StringArgumentType.word();
    }

    static ArgumentType<Double> doubleArg(double min, double max) {
        return DoubleArgumentType.doubleArg(min, max);
    }
}
