package danupon.elementalbows.client;

import danupon.elementalbows.Element;
import danupon.elementalbows.ElementalBowItem;
import danupon.elementalbows.ModSounds;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;

/** The sound of drawing, for every player in sight. Made here and not on the server, so it can stop with the draw. */
final class DrawSounds {
	private static final Int2ObjectMap<DrawSound> ACTIVE = new Int2ObjectOpenHashMap<>();

	private DrawSounds() {
	}

	static void clear() {
		ACTIVE.values().forEach(DrawSound::end);
		ACTIVE.clear();
	}

	static void tick(Minecraft client) {
		if (client.level == null || client.player == null) {
			clear();
			return;
		}
		for (AbstractClientPlayer player : client.level.players()) {
			Element element = player.isUsingItem() ? ElementalBowItem.elementOf(player.getUseItem()) : null;
			DrawSound current = ACTIVE.get(player.getId());
			int ticks = player.getTicksUsingItem();
			// Fewer ticks than before: released and drawn again between two ticks.
			if (current != null && (element != current.element || ticks < current.ticks)) {
				current.end();
				ACTIVE.remove(player.getId());
				current = null;
			}
			if (element == null) {
				continue;
			}
			if (current == null) {
				current = new DrawSound(player, element);
				ACTIVE.put(player.getId(), current);
				if (ticks < element.drawTicks) {
					client.getSoundManager().play(current);
				}
			}
			if (player == client.player && current.ticks < element.drawTicks && ticks >= element.drawTicks) {
				client.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.FULL_DRAW, 1.0F, 0.6F));
			}
			current.ticks = ticks;
		}
		ACTIVE.values().removeIf(sound -> {
			boolean gone = sound.player.isRemoved() || sound.player.level() != client.level;
			if (gone) {
				sound.end();
			}
			return gone;
		});
	}

	private static final class DrawSound extends AbstractTickableSoundInstance {
		private final AbstractClientPlayer player;
		private final Element element;
		private int ticks;

		private DrawSound(AbstractClientPlayer player, Element element) {
			super(ModSounds.get(element, ModSounds.Kind.DRAW), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
			this.player = player;
			this.element = element;
			this.volume = 0.7F;
			this.follow();
		}

		private void follow() {
			this.x = this.player.getX();
			this.y = this.player.getEyeY();
			this.z = this.player.getZ();
		}

		private void end() {
			this.stop();
		}

		@Override
		public void tick() {
			this.follow();
		}
	}
}
