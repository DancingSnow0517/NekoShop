package cn.dancingsnow.nekoshop.command;

import cn.dancingsnow.nekoshop.economy.AccountType;
import cn.dancingsnow.nekoshop.economy.PlayerShopCapability;
import cn.dancingsnow.nekoshop.economy.PlayerShopData;
import cn.dancingsnow.nekoshop.integration.ModIntegrations;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Custom Brigadier {@link ArgumentType} for targeting either a personal player account or an FTB Teams party account.
 * <p>
 * Supported syntax:
 * <ul>
 *     <li>{@code <playerName>} / {@code <playerUuid>} / {@code @s} / {@code @p} — personal account</li>
 *     <li>{@code personal:<player>} or {@code player:<player>} — explicit personal account</li>
 *     <li>{@code team:<teamShortName>} / {@code team:"Team Name"} / {@code team:<teamUuid>} — party team account</li>
 *     <li>{@code team:<player>} or {@code team:@s} — the party team of that online player</li>
 * </ul>
 */
public final class AccountTargetArgument implements ArgumentType<AccountTargetArgument.AccountSelector> {
    private static final Collection<String> EXAMPLES = List.of(
            "Steve",
            "@s",
            "personal:Steve",
            "team:@s",
            "team:MyParty#1a2b3c4d"
    );

    private static final SimpleCommandExceptionType ERROR_EMPTY_TARGET =
            new SimpleCommandExceptionType(Component.translatable("nekoshop.cmd.arg.empty_target"));
    private static final SimpleCommandExceptionType ERROR_TEAM_DISABLED =
            new SimpleCommandExceptionType(Component.translatable("nekoshop.cmd.arg.team_disabled"));
    private static final DynamicCommandExceptionType ERROR_PLAYER_NOT_FOUND =
            new DynamicCommandExceptionType(name -> Component.translatable("nekoshop.cmd.arg.player_not_found", name));
    private static final DynamicCommandExceptionType ERROR_PLAYER_NO_TEAM =
            new DynamicCommandExceptionType(name -> Component.translatable("nekoshop.cmd.arg.player_no_team", name));
    private static final DynamicCommandExceptionType ERROR_TEAM_NOT_FOUND =
            new DynamicCommandExceptionType(name -> Component.translatable("nekoshop.cmd.arg.team_not_found", name));
    private static final DynamicCommandExceptionType ERROR_TEAM_AMBIGUOUS =
            new DynamicCommandExceptionType(name -> Component.translatable("nekoshop.cmd.arg.team_ambiguous", name));

    private AccountTargetArgument() {
    }

    public static AccountTargetArgument account() {
        return new AccountTargetArgument();
    }

    public static ResolvedAccount getAccount(CommandContext<CommandSourceStack> context, String name)
            throws CommandSyntaxException {
        return context.getArgument(name, AccountSelector.class).resolve(context.getSource());
    }

    @Override
    public AccountSelector parse(StringReader reader) throws CommandSyntaxException {
        if (!reader.canRead()) {
            throw ERROR_EMPTY_TARGET.createWithContext(reader);
        }

        if (consumePrefixIgnoreCase(reader, "team:")) {
            if (!reader.canRead() || Character.isWhitespace(reader.peek())) {
                throw ERROR_EMPTY_TARGET.createWithContext(reader);
            }
            if (consumeSelfSelector(reader)) {
                return TeamSelfSelector.INSTANCE;
            }
            if (reader.peek() == '@') {
                EntitySelector selector = new EntitySelectorParser(reader, true).parse();
                return new TeamByEntitySelector(selector);
            }
            String query = readTokenOrQuoted(reader);
            if (query.isEmpty()) {
                throw ERROR_EMPTY_TARGET.createWithContext(reader);
            }
            return new TeamByQuerySelector(query);
        }

        if (consumePrefixIgnoreCase(reader, "personal:") || consumePrefixIgnoreCase(reader, "player:")) {
            if (!reader.canRead() || Character.isWhitespace(reader.peek())) {
                throw ERROR_EMPTY_TARGET.createWithContext(reader);
            }
            if (consumeSelfSelector(reader)) {
                return PersonalSelfSelector.INSTANCE;
            }
            if (reader.peek() == '@') {
                EntitySelector selector = new EntitySelectorParser(reader, true).parse();
                return new PersonalByEntitySelector(selector);
            }
            String token = readTokenOrQuoted(reader);
            if (token.isEmpty()) {
                throw ERROR_EMPTY_TARGET.createWithContext(reader);
            }
            return new PersonalByNameSelector(token);
        }

        if (consumeSelfSelector(reader)) {
            return PersonalSelfSelector.INSTANCE;
        }

        if (reader.peek() == '@') {
            EntitySelector selector = new EntitySelectorParser(reader, true).parse();
            return new PersonalByEntitySelector(selector);
        }

        String token = readTokenOrQuoted(reader);
        if (token.isEmpty()) {
            throw ERROR_EMPTY_TARGET.createWithContext(reader);
        }
        return new PersonalByNameSelector(token);
    }

    private static boolean consumeSelfSelector(StringReader reader) {
        int start = reader.getCursor();
        if (reader.getRemainingLength() < 2) {
            return false;
        }
        String s = reader.getString();
        if (s.charAt(start) == '@' && (s.charAt(start + 1) == 's' || s.charAt(start + 1) == 'S')) {
            int after = start + 2;
            if (after >= s.length() || Character.isWhitespace(s.charAt(after))) {
                reader.setCursor(after);
                return true;
            }
        }
        return false;
    }

    private static boolean consumePrefixIgnoreCase(StringReader reader, String prefix) {
        int start = reader.getCursor();
        if (reader.getRemainingLength() < prefix.length()) {
            return false;
        }
        String slice = reader.getString().substring(start, start + prefix.length());
        if (slice.equalsIgnoreCase(prefix)) {
            reader.setCursor(start + prefix.length());
            return true;
        }
        return false;
    }

    private static String readTokenOrQuoted(StringReader reader) throws CommandSyntaxException {
        if (!reader.canRead()) {
            return "";
        }
        char first = reader.peek();
        if (first == '"' || first == '\'') {
            return reader.readQuotedString().trim();
        }
        int start = reader.getCursor();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            reader.skip();
        }
        return reader.getString().substring(start, reader.getCursor()).trim();
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        if (context.getSource() instanceof CommandSourceStack source) {
            return suggestAccounts(source, builder);
        }
        // Client-side fallback suggestions (when server-side provider isn't attached)
        if (remaining.startsWith("team:")) {
            suggestIfMatches(builder, "team:@s", remaining);
            if (context.getSource() instanceof SharedSuggestionProvider shared) {
                for (String playerName : shared.getOnlinePlayerNames()) {
                    suggestIfMatches(builder, "team:" + playerName, remaining);
                }
            }
            return builder.buildFuture();
        }
        if (remaining.startsWith("personal:")) {
            suggestIfMatches(builder, "personal:@s", remaining);
            if (context.getSource() instanceof SharedSuggestionProvider shared) {
                for (String playerName : shared.getOnlinePlayerNames()) {
                    suggestIfMatches(builder, "personal:" + playerName, remaining);
                }
            }
            return builder.buildFuture();
        }
        suggestIfMatches(builder, "@s", remaining);
        suggestIfMatches(builder, "personal:", remaining);
        suggestIfMatches(builder, "team:", remaining);
        if (context.getSource() instanceof SharedSuggestionProvider shared) {
            for (String playerName : shared.getOnlinePlayerNames()) {
                suggestIfMatches(builder, playerName, remaining);
            }
        }
        return builder.buildFuture();
    }

    /**
     * Server-side suggestion provider (attached via {@code .suggests(AccountTargetArgument::suggestAccounts)})
     * so clients receive live online player names and FTB Teams party team names.
     */
    public static CompletableFuture<Suggestions> suggestAccounts(CommandContext<CommandSourceStack> context,
                                                                 SuggestionsBuilder builder) {
        return suggestAccounts(context.getSource(), builder);
    }

    private static CompletableFuture<Suggestions> suggestAccounts(CommandSourceStack source,
                                                                  SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        MinecraftServer server = source.getServer();
        boolean teamEnabled = ModIntegrations.isTeamFeatureEnabled();
        boolean isTeamPrefix = remaining.startsWith("team:");
        boolean isPersonalPrefix = remaining.startsWith("personal:") || remaining.startsWith("player:");

        if (isTeamPrefix) {
            if (teamEnabled) {
                if (source.getEntity() instanceof ServerPlayer sp && ModIntegrations.getTeamInfo(sp).isPresent()) {
                    suggestIfMatches(builder, "team:@s", remaining);
                }
                for (ModIntegrations.TeamEntry team : ModIntegrations.getAllPartyTeams()) {
                    String token = formatTeamToken(team.shortName());
                    if (token.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                        builder.suggest(token, Component.literal(team.displayName()));
                    }
                }
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    Optional<ModIntegrations.TeamInfo> optTeam = ModIntegrations.getTeamInfo(player);
                    if (optTeam.isPresent()) {
                        String token = "team:" + player.getGameProfile().getName();
                        if (token.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                            builder.suggest(token, Component.translatable("nekoshop.cmd.team_label", optTeam.get().teamName()));
                        }
                    }
                }
            }
            return builder.buildFuture();
        }

        if (isPersonalPrefix) {
            String prefix = remaining.startsWith("player:") ? "player:" : "personal:";
            if (source.getEntity() instanceof ServerPlayer) {
                suggestIfMatches(builder, prefix + "@s", remaining);
            }
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                suggestIfMatches(builder, prefix + player.getGameProfile().getName(), remaining);
            }
            return builder.buildFuture();
        }

        // Unprefixed: suggest online players, @s, explicit personal:/team: prefixes, and party teams
        if (source.getEntity() instanceof ServerPlayer) {
            suggestIfMatches(builder, "@s", remaining);
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            String name = player.getGameProfile().getName();
            suggestIfMatches(builder, name, remaining);
            suggestIfMatches(builder, "personal:" + name, remaining);
        }
        if (teamEnabled) {
            if (source.getEntity() instanceof ServerPlayer sp && ModIntegrations.getTeamInfo(sp).isPresent()) {
                suggestIfMatches(builder, "team:@s", remaining);
            }
            for (ModIntegrations.TeamEntry team : ModIntegrations.getAllPartyTeams()) {
                String token = formatTeamToken(team.shortName());
                if (token.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                    builder.suggest(token, Component.literal(team.displayName()));
                }
            }
        }
        return builder.buildFuture();
    }

    private static String formatTeamToken(String shortName) {
        if (shortName.indexOf(' ') >= 0) {
            return "team:\"" + shortName.replace("\"", "\\\"") + "\"";
        }
        return "team:" + shortName;
    }

    private static void suggestIfMatches(SuggestionsBuilder builder, String candidate, String remainingLower) {
        if (candidate.toLowerCase(Locale.ROOT).startsWith(remainingLower)) {
            builder.suggest(candidate);
        }
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }

    // -------------------------------------------------------------------------
    // Parsed selectors & resolved account abstraction
    // -------------------------------------------------------------------------

    public interface AccountSelector {
        ResolvedAccount resolve(CommandSourceStack source) throws CommandSyntaxException;
    }

    private enum PersonalSelfSelector implements AccountSelector {
        INSTANCE;

        @Override
        public ResolvedAccount resolve(CommandSourceStack source) throws CommandSyntaxException {
            return new ResolvedAccount.Personal(source.getPlayerOrException());
        }
    }

    private enum TeamSelfSelector implements AccountSelector {
        INSTANCE;

        @Override
        public ResolvedAccount resolve(CommandSourceStack source) throws CommandSyntaxException {
            if (!ModIntegrations.isTeamFeatureEnabled()) {
                throw ERROR_TEAM_DISABLED.create();
            }
            ServerPlayer player = source.getPlayerOrException();
            Optional<ModIntegrations.TeamInfo> opt = ModIntegrations.getTeamInfo(player);
            if (opt.isEmpty()) {
                throw ERROR_PLAYER_NO_TEAM.create(player.getDisplayName());
            }
            ModIntegrations.TeamInfo info = opt.get();
            return new ResolvedAccount.Team(info.teamId(), info.teamName());
        }
    }

    private record PersonalByEntitySelector(EntitySelector selector) implements AccountSelector {
        @Override
        public ResolvedAccount resolve(CommandSourceStack source) throws CommandSyntaxException {
            ServerPlayer player = selector.findSinglePlayer(source);
            return new ResolvedAccount.Personal(player);
        }
    }

    private record PersonalByNameSelector(String query) implements AccountSelector {
        @Override
        public ResolvedAccount resolve(CommandSourceStack source) throws CommandSyntaxException {
            ServerPlayer player = findOnlinePlayer(source.getServer(), query);
            if (player == null) {
                throw ERROR_PLAYER_NOT_FOUND.create(query);
            }
            return new ResolvedAccount.Personal(player);
        }
    }

    private record TeamByEntitySelector(EntitySelector selector) implements AccountSelector {
        @Override
        public ResolvedAccount resolve(CommandSourceStack source) throws CommandSyntaxException {
            if (!ModIntegrations.isTeamFeatureEnabled()) {
                throw ERROR_TEAM_DISABLED.create();
            }
            ServerPlayer player = selector.findSinglePlayer(source);
            Optional<ModIntegrations.TeamInfo> opt = ModIntegrations.getTeamInfo(player);
            if (opt.isEmpty()) {
                throw ERROR_PLAYER_NO_TEAM.create(player.getDisplayName());
            }
            ModIntegrations.TeamInfo info = opt.get();
            return new ResolvedAccount.Team(info.teamId(), info.teamName());
        }
    }

    private record TeamByQuerySelector(String query) implements AccountSelector {
        @Override
        public ResolvedAccount resolve(CommandSourceStack source) throws CommandSyntaxException {
            if (!ModIntegrations.isTeamFeatureEnabled()) {
                throw ERROR_TEAM_DISABLED.create();
            }
            List<ModIntegrations.TeamEntry> matches = ModIntegrations.findPartyTeams(query);
            if (matches.size() == 1) {
                ModIntegrations.TeamEntry team = matches.get(0);
                return new ResolvedAccount.Team(team.teamId(), team.displayName());
            }
            if (matches.size() > 1) {
                throw ERROR_TEAM_AMBIGUOUS.create(query);
            }
            // Fallback: resolve online player by name/UUID and target their party team
            ServerPlayer player = findOnlinePlayer(source.getServer(), query);
            if (player != null) {
                Optional<ModIntegrations.TeamInfo> opt = ModIntegrations.getTeamInfo(player);
                if (opt.isEmpty()) {
                    throw ERROR_PLAYER_NO_TEAM.create(player.getDisplayName());
                }
                ModIntegrations.TeamInfo info = opt.get();
                return new ResolvedAccount.Team(info.teamId(), info.teamName());
            }
            throw ERROR_TEAM_NOT_FOUND.create(query);
        }
    }

    private static ServerPlayer findOnlinePlayer(MinecraftServer server, String query) {
        ServerPlayer byName = server.getPlayerList().getPlayerByName(query);
        if (byName != null) {
            return byName;
        }
        try {
            UUID uuid = UUID.fromString(query);
            return server.getPlayerList().getPlayer(uuid);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public sealed interface ResolvedAccount permits ResolvedAccount.Personal, ResolvedAccount.Team {
        AccountType type();

        Component displayLabel();

        long getBalance();

        long addBalance(long amount);

        long takeBalance(long amount);

        long setBalance(long amount);

        boolean clearLimitRecord(String key);

        int clearAllLimitRecords();

        Set<String> getLimitRecordKeys();

        record Personal(ServerPlayer player) implements ResolvedAccount {
            @Override
            public AccountType type() {
                return AccountType.PERSONAL;
            }

            @Override
            public Component displayLabel() {
                return player.getDisplayName();
            }

            private PlayerShopData data() {
                PlayerShopData data = PlayerShopCapability.get(player);
                data.ensureInitialBalance();
                return data;
            }

            @Override
            public long getBalance() {
                return data().getBalance();
            }

            @Override
            public long addBalance(long amount) {
                return data().addBalance(amount);
            }

            @Override
            public long takeBalance(long amount) {
                PlayerShopData d = data();
                long taken = Math.min(d.getBalance(), amount);
                d.subtractBalance(taken);
                return taken;
            }

            @Override
            public long setBalance(long amount) {
                PlayerShopData d = data();
                d.setBalance(amount);
                return d.getBalance();
            }

            @Override
            public boolean clearLimitRecord(String key) {
                return PlayerShopCapability.get(player).clearLimitRecord(key);
            }

            @Override
            public int clearAllLimitRecords() {
                return PlayerShopCapability.get(player).clearAllLimitRecords();
            }

            @Override
            public Set<String> getLimitRecordKeys() {
                return PlayerShopCapability.get(player).getLimitRecordKeys();
            }
        }

        record Team(UUID teamId, String teamName) implements ResolvedAccount {
            @Override
            public AccountType type() {
                return AccountType.TEAM;
            }

            @Override
            public Component displayLabel() {
                return Component.translatable("nekoshop.cmd.team_label", teamName);
            }

            @Override
            public long getBalance() {
                return ModIntegrations.getTeamBalance(teamId);
            }

            @Override
            public long addBalance(long amount) {
                return ModIntegrations.addTeamBalance(teamId, amount);
            }

            @Override
            public long takeBalance(long amount) {
                long taken = Math.min(getBalance(), amount);
                ModIntegrations.subtractTeamBalance(teamId, taken);
                return taken;
            }

            @Override
            public long setBalance(long amount) {
                ModIntegrations.setTeamBalance(teamId, amount);
                return getBalance();
            }

            @Override
            public boolean clearLimitRecord(String key) {
                return ModIntegrations.clearTeamLimitRecord(teamId, key);
            }

            @Override
            public int clearAllLimitRecords() {
                return ModIntegrations.clearAllTeamLimitRecords(teamId);
            }

            @Override
            public Set<String> getLimitRecordKeys() {
                return ModIntegrations.getTeamLimitKeys(teamId);
            }
        }
    }
}
