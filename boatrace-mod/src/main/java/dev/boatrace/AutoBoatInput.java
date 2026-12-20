package dev.boatrace;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;

/**
 * Autopilot lodki w stylu wyscigowym:
 *  - zawsze trzyma gaz (maks. predkosc),
 *  - skanuje wachlarz promieni i jedzie w strone NAJDALSZEGO wolnego punktu,
 *    co naturalnie sciaga zakrety (linia po wewnetrznej),
 *  - kazdy promien jest "szeroki" (3 sondy: srodek + boki lodki) i wygladzany
 *    sasiednimi katami, wiec trzyma margines od band,
 *  - tlumi sterowanie predkoscia obrotu, zeby nie zygzakowac.
 */
public class AutoBoatInput extends Input {
	private static final int MAX_TURN_DEG = 84;
	private static final int STEP_DEG = 6;
	private static final double HALF_WIDTH = 0.75;   // polowa szerokosci sondowania
	private static final float DEADZONE_DEG = 2.5f;
	private static final float RATE_DAMP = 5.0f;     // tlumienie wg predkosci obrotu
	private static final double STRAIGHT_BIAS = 0.07; // preferencja jazdy prosto
	private static final double HYSTERESIS_BONUS = 2.5;

	private final Input delegate;
	private final BlockPos.Mutable pos = new BlockPos.Mutable();

	private float prevYaw;
	private boolean havePrevYaw = false;
	private float prevTarget;
	private boolean haveTarget = false;

	public AutoBoatInput(Input delegate) {
		this.delegate = delegate;
	}

	@Override
	public void tick(boolean slowDown, float slowDownFactor) {
		// Najpierw normalna klawiatura (zeby reczne sterowanie dalej dzialalo).
		delegate.tick(slowDown, slowDownFactor);
		this.playerInput = delegate.playerInput;
		this.movementVector = delegate.movementVector;

		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity player = mc.player;

		if (!BoatRaceClient.autopilot || player == null || mc.world == null
				|| !(player.getVehicle() instanceof AbstractBoatEntity boat)) {
			havePrevYaw = false;
			haveTarget = false;
			return;
		}

		// S = reczny hamulec, autopilot oddaje stery na ten tick.
		if (delegate.playerInput.backward()) return;

		float yaw = boat.getYaw();
		float yawRate = havePrevYaw ? MathHelper.wrapDegrees(yaw - prevYaw) : 0.0f;
		prevYaw = yaw;
		havePrevYaw = true;

		Vec3d vel = boat.getVelocity();
		double speed = Math.hypot(vel.x, vel.z); // bloki/tick
		double look = MathHelper.clamp(20.0 + speed * 50.0, 24.0, 70.0);

		float target = chooseYaw(mc.world, boat, yaw, look);
		float delta = MathHelper.wrapDegrees(target - yaw) - RATE_DAMP * yawRate;

		boolean right = delta > DEADZONE_DEG;
		boolean left = delta < -DEADZONE_DEG;

		this.playerInput = new PlayerInput(true, false, left, right, false, false, false);
		this.movementVector = new Vec2f(0.0f, 1.0f);
	}

	private float chooseYaw(World world, AbstractBoatEntity boat, float baseYaw, double look) {
		int n = (2 * MAX_TURN_DEG) / STEP_DEG + 1;
		double[] dist = new double[n];
		double[] blue = new double[n];
		double[] out = new double[2];

		for (int i = 0; i < n; i++) {
			float off = -MAX_TURN_DEG + i * STEP_DEG;
			castRay(world, boat, baseYaw + off, look, out);
			dist[i] = out[0];
			blue[i] = out[1];
		}

		float bestYaw = baseYaw;
		double bestScore = -1e9;
		for (int i = 0; i < n; i++) {
			// Margines: ocena = najgorszy z trzech sasiednich katow.
			double eff = dist[i];
			if (i > 0) eff = Math.min(eff, dist[i - 1]);
			if (i < n - 1) eff = Math.min(eff, dist[i + 1]);

			float off = -MAX_TURN_DEG + i * STEP_DEG;
			float candYaw = baseYaw + off;
			double score = eff + blue[i] * 3.0 - STRAIGHT_BIAS * Math.abs(off);

			// Histereza: nie przeskakuj miedzy celami co tick.
			if (haveTarget && Math.abs(MathHelper.wrapDegrees(candYaw - prevTarget)) < 8.0f) {
				score += HYSTERESIS_BONUS;
			}
			if (score > bestScore) {
				bestScore = score;
				bestYaw = candYaw;
			}
		}
		prevTarget = bestYaw;
		haveTarget = true;
		return bestYaw;
	}

	/**
	 * Rzuca "szeroki" promien (srodek + dwa boki lodki) i zwraca w out[0] odleglosc
	 * do pierwszej przeszkody lub krawedzi lodu, a w out[1] odsetek blue ice na srodku.
	 */
	private void castRay(World world, AbstractBoatEntity boat, float yawDeg, double maxDist, double[] out) {
		double rad = Math.toRadians(yawDeg);
		double dx = -Math.sin(rad);
		double dz = Math.cos(rad);
		double px = -dz; // prostopadle
		double pz = dx;

		double bx = boat.getX();
		double bz = boat.getZ();
		int baseY = MathHelper.floor(boat.getY() - 0.05);

		double best = maxDist;
		double blueCount = 0;
		double samples = 0;

		for (int s = -1; s <= 1; s++) {
			double lat = s * HALF_WIDTH;
			double hit = maxDist;
			int offIce = 0;

			for (double d = 1.0; d <= maxDist; d += (d < 20.0 ? 1.0 : 2.0)) {
				int ix = MathHelper.floor(bx + dx * d + px * lat);
				int iz = MathHelper.floor(bz + dz * d + pz * lat);

				// Banda / przeszkoda na wysokosci lodki (ignorujemy dywany, sniegi itp.).
				pos.set(ix, baseY + 1, iz);
				BlockState at = world.getBlockState(pos);
				VoxelShape shape = at.getCollisionShape(world, pos);
				if (!shape.isEmpty() && shape.getMax(Direction.Axis.Y) > 0.3) {
					hit = d;
					break;
				}

				pos.set(ix, baseY, iz);
				BlockState below = world.getBlockState(pos);
				boolean ice = below.isIn(BlockTags.ICE);
				if (s == 0) samples++;
				if (ice) {
					offIce = 0;
					if (s == 0 && below.isOf(Blocks.BLUE_ICE)) blueCount++;
				} else if (++offIce >= 2) {
					hit = d; // koniec toru (woda / ziemia)
					break;
				}
			}
			best = Math.min(best, hit);
		}

		out[0] = best;
		out[1] = samples > 0 ? blueCount / samples : 0.0;
	}
}
