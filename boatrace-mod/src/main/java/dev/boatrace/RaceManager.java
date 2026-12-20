package dev.boatrace;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

/**
 * Logika wyscigu: linia mety/startu, liczenie okrazen (swoich i rywali),
 * szacowanie pozycji i wynik na mecie.
 *
 * Rywale = inne lodki z pasazerem, ktore widzi klient (zasieg ~128 blokow).
 */
public class RaceManager {
	public static final int TOTAL_LAPS = 2;
	public static final int OPPONENTS = 8;
	public static final int TOP = 3;
	public static final double RADIUS = 7.0;   // promien strefy mety (bloki)

	public static Vec3d finish;                 // null = nie ustawiona
	public static boolean racing = false;
	public static int myLaps = 0;
	public static int livePosition = 1;
	public static int finalPosition = 0;        // 0 = wyscig nie zakonczony

	private static boolean myArmed = false;
	private static int hudTimer = 0;
	private static final Map<Integer, Opp> opps = new HashMap<>();

	private static class Opp {
		int laps;
		boolean armed;
		long lastCross;
	}

	public static void setFinishHere(MinecraftClient c) {
		if (c.player == null) return;
		finish = myPos(c);
		racing = false;
		myLaps = 0;
		finalPosition = 0;
		opps.clear();
		c.player.sendMessage(Text.literal("Linia startu/mety ustawiona tutaj."), true);
	}

	public static void start(MinecraftClient c) {
		if (c.player == null) return;
		if (finish == null) setFinishHere(c);
		myLaps = 0;
		finalPosition = 0;
		livePosition = 1;
		opps.clear();
		myArmed = horizDist(myPos(c), finish) >= RADIUS; // jesli stoimy na mecie, trzeba najpierw ja opuscic
		racing = true;
		BoatRaceClient.autopilot = true;
		c.player.sendMessage(Text.literal("START! " + TOTAL_LAPS + " okrazenia, cel: top " + TOP), true);
	}

	public static void stop() {
		racing = false;
		BoatRaceClient.autopilot = false;
	}

	public static void tick(MinecraftClient c) {
		if (!racing || finish == null || c.player == null || c.world == null) return;

		long now = c.world.getTime();
		Vec3d me = myPos(c);
		boolean inside = horizDist(me, finish) < RADIUS;

		// --- moje okrazenia ---
		if (!inside) {
			myArmed = true;
		} else if (myArmed) {
			myArmed = false;
			myLaps++;
			if (myLaps >= TOTAL_LAPS) {
				finishRace(c);
				return;
			}
			c.player.sendMessage(Text.literal("Okrazenie " + myLaps + "/" + TOTAL_LAPS + " ukonczone"), true);
		}

		// --- rywale ---
		Entity mine = c.player.getVehicle();
		Box box = c.player.getBoundingBox().expand(128.0);
		double yawRad = Math.toRadians(mine != null ? mine.getYaw() : c.player.getYaw());
		double fx = -Math.sin(yawRad);
		double fz = Math.cos(yawRad);

		int ahead = 0;
		for (AbstractBoatEntity b : c.world.getEntitiesByClass(
				AbstractBoatEntity.class, box, e -> e != mine && e.hasPassengers())) {
			Vec3d bp = b.getPos();
			boolean bInside = horizDist(bp, finish) < RADIUS;
			Opp o = opps.computeIfAbsent(b.getId(), id -> {
				Opp n = new Opp();
				n.armed = !bInside;
				return n;
			});

			if (!bInside) {
				o.armed = true;
			} else if (o.armed) {
				o.armed = false;
				o.laps++;
				o.lastCross = now;
			}

			// Szacowanie: kto jest przed nami.
			if (o.laps > myLaps) {
				ahead++;
			} else if (o.laps == myLaps) {
				double dx = bp.x - me.x;
				double dz = bp.z - me.z;
				if (dx * fx + dz * fz > 0) ahead++;
			}
		}
		livePosition = 1 + ahead;

		// --- HUD co pol sekundy ---
		if (++hudTimer >= 10) {
			hudTimer = 0;
			Formatting color = livePosition <= TOP ? Formatting.GREEN : Formatting.RED;
			c.player.sendMessage(Text.literal(
				"Okr. " + (myLaps + 1) + "/" + TOTAL_LAPS + "  |  miejsce ~" + livePosition + "/" + (OPPONENTS + 1)
			).formatted(color), true);
		}
	}

	private static void finishRace(MinecraftClient c) {
		int finishedBefore = 0;
		for (Opp o : opps.values()) {
			if (o.laps >= TOTAL_LAPS) finishedBefore++;
		}
		finalPosition = 1 + finishedBefore;
		racing = false;
		BoatRaceClient.autopilot = false;

		boolean top = finalPosition <= TOP;
		Text msg = Text.literal("META! Miejsce " + finalPosition + "/" + (OPPONENTS + 1)
			+ (top ? "  -  jest top " + TOP + "!" : "  -  poza top " + TOP))
			.formatted(top ? Formatting.GREEN : Formatting.RED);
		c.player.sendMessage(msg, true);
		c.player.sendMessage(msg, false);
	}

	private static Vec3d myPos(MinecraftClient c) {
		Entity v = c.player.getVehicle();
		return v != null ? v.getPos() : c.player.getPos();
	}

	private static double horizDist(Vec3d a, Vec3d b) {
		double dx = a.x - b.x;
		double dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}
}
