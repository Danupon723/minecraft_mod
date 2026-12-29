package danupon.eclipsetools;

/** Every number that decides how strong the tools are. Damage and attack speed are the values the tooltip shows. */
public final class Balance {
	public static final int DURABILITY = 3000;
	public static final int ENCHANTMENT_VALUE = 18;

	public static final float FAST_SPEED = 20;
	public static final float HAMMER_SPEED = 9;

	public static final float PICKAXE_DAMAGE = 10;
	public static final float PICKAXE_ATTACK_SPEED = 1.2F;
	public static final float AXE_DAMAGE = 18;
	public static final float AXE_ATTACK_SPEED = 1.0F;
	public static final float SHOVEL_DAMAGE = 9;
	public static final float SHOVEL_ATTACK_SPEED = 1.0F;
	public static final float HOE_DAMAGE = 5;
	public static final float HOE_ATTACK_SPEED = 3.0F;
	public static final float HAMMER_DAMAGE = 16;
	public static final float HAMMER_ATTACK_SPEED = 0.8F;

	public static final int ORE_SIGHT_RADIUS = 10;
	public static final int ORE_SIGHT_TICKS = 8 * 20;
	public static final int ORE_SIGHT_COOLDOWN = 30 * 20;

	/** Totals, the block the player broke included. */
	public static final int MAX_LOGS = 64;
	public static final int MAX_COLUMN = 16;
	/** How many connected logs are searched for leaves, so that very tall trees still count as trees. */
	public static final int MAX_LOG_SCAN = 512;

	/** The hammer always takes neighbours up to this hardness, harder ones only along with an equally hard centre. */
	public static final float HAMMER_HARDNESS = 5;

	public static final int HAMMER_SOUND_GAP = 3;
	public static final int CRYSTAL_SOUND_GAP = 4;
	/** Extra blocks whose breaking effect is also sent to the player who did it. */
	public static final int MAX_BREAK_EFFECTS = 16;

	private Balance() {
	}
}
