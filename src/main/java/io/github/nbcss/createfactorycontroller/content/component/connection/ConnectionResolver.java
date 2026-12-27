package io.github.nbcss.createfactorycontroller.content.component.connection;

import com.simibubi.create.foundation.utility.CreateLang;
import io.github.nbcss.createfactorycontroller.content.component.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * The single, side-agnostic validator for a connection between two components. Used identically by the hover preview,
 * the client commit, and the server apply, so the server can never be more permissive than the UI.
 */
public final class ConnectionResolver {

    /** Outcome of {@link #resolve}: the resolved type + directed endpoints, and the {@link ValidationResult}
     *  (carrying a lazy success or failure message). */
    public record Result(@Nullable Connection.Type type,
                         @Nullable VirtualComponentPosition source,
                         @Nullable VirtualComponentPosition sink,
                         ValidationResult validation) {
        public boolean ok() { return type != null && validation.isSuccess(); }

        static Result fail(Supplier<Component> message) {
            return new Result(null, null, null, ValidationResult.fail(message));
        }
    }

    private static final Comparator<Candidate> SCORE = Comparator.comparingDouble(Candidate::score).reversed();
    private static final Comparator<Candidate> PRIORITY = SCORE.thenComparingInt(c -> c.type().registrationOrder());

    /** An oriented port match. Keep invalid choices in the picker and validate only the selected one. */
    public record Candidate(Connection.Type type, VirtualComponentBehaviour source, VirtualComponentBehaviour sink,
                            boolean inherited, double score) {
        private ValidationResult validateSource() {
            return source.validateAsSource(inherited ? type.parent() : type, sink);
        }

        public ValidationResult validate() {
            ValidationResult vr = validateSource();
            if (vr.isSuccess()) vr = sink.validateAsSink(type, source);
            if (!vr.isSuccess()) return vr;
            if (sink.incomingConnection(source.position(), type) != null)
                return ValidationResult.fail(() -> Component.translatable("createfactorycontroller.connection.already_connected")
                        .withStyle(ChatFormatting.RED));
            return new ValidationResult(true, () -> type.successMessage(source, sink));
        }

        public Result result() {
            return new Result(type, source.position(), sink.position(), validate());
        }
    }

    /** Port lists may change with component mode. Snapshot them only for this resolution. */
    private record Ports(VirtualComponentBehaviour component, List<ConnectionCapability> declared) {
        Ports(VirtualComponentBehaviour component) {
            this(component, component.ports());
        }

        @Nullable
        ConnectionCapability find(Connection.Type type) {
            for (ConnectionCapability port : declared)
                if (type.equals(port.type())) return port;
            return null;
        }

        @Nullable
        Candidate from(Ports source, @Nullable ConnectionCapability sink) {
            if (sink == null || !sink.role().canSink()) return null;
            Connection.Type type = sink.type();
            if (type == null || Connection.Type.get(type.name()) != type) return null;
            ConnectionCapability declaredSource = source.find(type);
            ConnectionCapability output = declaredSource;
            if (output == null || !output.role().canSource()) {
                if (type.parent() == null) return null;
                output = source.find(type.parent());
                if (output == null || !output.role().canSource()) return null;
            }
            return new Candidate(type, source.component, component, declaredSource == null,
                    output.sourceOrder() * sink.sinkOrder());
        }
    }

    /** The preferred sink wins if both directions are possible. Only declared sinks can receive a type. */
    public static List<Candidate> candidates(@Nullable VirtualComponentBehaviour a,
                                              @Nullable VirtualComponentBehaviour b,
                                              @Nullable VirtualComponentBehaviour creationSink) {
        if (a == null || b == null || a.position().equals(b.position())) return List.of();
        Ports first = new Ports(creationSink == a ? a : b);
        Ports second = new Ports(creationSink == a ? b : a);
        List<Candidate> out = new ArrayList<>();
        for (ConnectionCapability port : first.declared) {
            Candidate candidate = first.from(second, port);
            if (candidate != null) out.add(candidate);
        }
        nextPort:
        for (ConnectionCapability port : second.declared) {
            if (!port.role().canSink()) continue;
            for (Candidate candidate : out)
                if (candidate.type().equals(port.type())) continue nextPort;
            Candidate candidate = second.from(first, port);
            if (candidate != null) out.add(candidate);
        }
        out.sort(PRIORITY);
        return out;
    }

    public static List<Connection.Type> possibleTypes(@Nullable VirtualComponentBehaviour a,
                                                      @Nullable VirtualComponentBehaviour b,
                                                      @Nullable VirtualComponentBehaviour creationSink) {
        return candidates(a, b, creationSink).stream().map(Candidate::type).toList();
    }

    public static Result resolve(@Nullable VirtualComponentBehaviour a,
                                 @Nullable VirtualComponentBehaviour b,
                                 @Nullable VirtualComponentBehaviour creationSink) {
        if (a == null || b == null || a.position().equals(b.position())) return Result.fail(ConnectionResolver::aborted);
        List<Candidate> choices = candidates(a, b, creationSink);
        return choices.isEmpty() ? Result.fail(() -> cannotConnect(a, b)) : choices.getFirst().result();
    }

    public static Result resolveAs(@Nullable VirtualComponentBehaviour a,
                                   @Nullable VirtualComponentBehaviour b,
                                   @Nullable VirtualComponentBehaviour creationSink,
                                   Connection.Type type) {
        if (a == null || b == null || a.position().equals(b.position())) return Result.fail(ConnectionResolver::aborted);
        Ports first = new Ports(creationSink == a ? a : b);
        Ports second = new Ports(creationSink == a ? b : a);
        Candidate candidate = first.from(second, first.find(type));
        if (candidate == null) candidate = second.from(first, second.find(type));
        return candidate == null ? Result.fail(() -> cannotConnect(a, b)) : candidate.result();
    }

    public static List<Candidate> loopCandidates(@Nullable VirtualComponentBehaviour c) {
        if (c == null) return List.of();
        Ports ports = new Ports(c);
        List<Candidate> out = new ArrayList<>();
        for (ConnectionCapability port : ports.declared) {
            Candidate candidate = ports.from(ports, port);
            if (candidate != null) out.add(candidate);
        }
        out.sort(SCORE);   // preserve declaration order for tied loops
        return out;
    }

    public static List<Connection.Type> loopTypes(@Nullable VirtualComponentBehaviour c) {
        return loopCandidates(c).stream().map(Candidate::type).toList();
    }

    public static Result resolveLoop(@Nullable VirtualComponentBehaviour c) {
        if (c == null) return Result.fail(ConnectionResolver::aborted);
        List<Candidate> choices = loopCandidates(c);
        return choices.isEmpty() ? Result.fail(() -> cannotConnect(c, c)) : choices.getFirst().result();
    }

    public static Result resolveLoopAs(@Nullable VirtualComponentBehaviour c, @Nullable Connection.Type type) {
        if (c == null || type == null) return Result.fail(ConnectionResolver::aborted);
        Candidate candidate = directed(type, c, c);
        return candidate == null ? Result.fail(() -> cannotConnect(c, c)) : candidate.result();
    }

    @Nullable
    private static Candidate directed(Connection.Type type, VirtualComponentBehaviour source, VirtualComponentBehaviour sink) {
        Ports target = new Ports(sink);
        return target.from(source == sink ? target : new Ports(source), target.find(type));
    }

    /** Check saved port compatibility without reapplying capacity limits to already assigned inputs. */
    public static boolean canImport(Connection.Type type, VirtualComponentBehaviour source, VirtualComponentBehaviour sink) {
        Candidate candidate = directed(type, source, sink);
        return candidate != null && (type.parent() == null || candidate.validateSource().isSuccess());
    }

    public static ValidationResult validate(@Nullable Connection.Type type,
                                            @Nullable VirtualComponentBehaviour source,
                                            @Nullable VirtualComponentBehaviour sink) {
        if (type == null || source == null || sink == null || source.position().equals(sink.position()))
            return ValidationResult.fail(ConnectionResolver::aborted);
        Candidate candidate = directed(type, source, sink);
        return candidate == null ? ValidationResult.fail(() -> cannotConnect(source, sink)) : candidate.validate();
    }

    private static Component aborted() {
        return CreateLang.translate("factory_panel.connection_aborted").style(ChatFormatting.RED).component();
    }

    /** "{@code a} cannot connect to {@code b}" — the generic failure for two identified, incompatible components
     *  (no shared/matching connection type or direction).*/
    public static Component cannotConnect(VirtualComponentBehaviour a, VirtualComponentBehaviour b) {
        return Component.translatable("createfactorycontroller.connection.cannot_connect", a.displayName(), b.displayName())
                .withStyle(ChatFormatting.RED);
    }
}
