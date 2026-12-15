package com.mfn233.tlmslashbladefix.client;

import net.minecraft.client.Minecraft;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 客户端命令 {@code /tlmslashbladefix config}（别名 {@code /tlmfix}），
 * 直接在游戏里打开本 mod 的配置界面，不用绕到模组列表。
 */
public class CommandTlmFix implements ICommand {

    @Override
    public String getName() {
        return "tlmslashbladefix";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/tlmslashbladefix config";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("tlmfix");
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length > 0 && !"config".equalsIgnoreCase(args[0])) {
            throw new CommandException(getUsage(sender));
        }
        Minecraft.getMinecraft().displayGuiScreen(new TlmFixConfigGui(null));
    }

    @Override
    public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
        return true;
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args,
                                          @Nullable BlockPos targetPos) {
        return args.length == 1 ? Collections.singletonList("config") : Collections.<String>emptyList();
    }

    @Override
    public boolean isUsernameIndex(String[] args, int index) {
        return false;
    }

    @Override
    public int compareTo(ICommand o) {
        return getName().compareTo(o.getName());
    }
}
