package net.modfest.fireblanket.mixin.entity_perf;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.function.BooleanSupplier;

@Mixin(value = Entity.class, priority = 900)
public abstract class MixinEntity {
	@Shadow
	public abstract AABB getBoundingBox();

	@Shadow
	public abstract boolean isAlive();

	@Shadow
	public abstract Level level();

	@Shadow
	protected abstract void onInsideBlock(final BlockState state, final BooleanSupplier centerInsideBlock);

	/**
	 * @author jaskarth
	 *
	 * @reason Optimized YXZ order
	 *
	 * @deprecated block collision has been reworked
	 */
//	@Overwrite
//	public void checkBlockCollision() {
//		Box box = this.getBoundingBox();
//		BlockPos blockPos = BlockPos.ofFloored(box.minX + 1.0E-7, box.minY + 1.0E-7, box.minZ + 1.0E-7);
//		BlockPos blockPos2 = BlockPos.ofFloored(box.maxX - 1.0E-7, box.maxY - 1.0E-7, box.maxZ - 1.0E-7);
//		if (this.getLevel().isRegionLoaded(blockPos, blockPos2)) {
//			BlockPos.Mutable mutable = new BlockPos.Mutable();
//
//			// YXZ
//			for (int y = blockPos.getY(); y <= blockPos2.getY(); y++) {
//				for (int x = blockPos.getX(); x <= blockPos2.getX(); x++) {
//					for (int z = blockPos.getZ(); z <= blockPos2.getZ(); z++) {
//						if (!this.isAlive()) {
//							return;
//						}
//
//						mutable.set(x, y, z);
//						BlockState blockState = this.getLevel().getBlockState(mutable);
//
//						try {
//							blockState.onEntityCollision(this.getLevel(), mutable, (Entity) (Object) this);
//							this.onBlockCollision(blockState);
//						} catch (Throwable var12) {
//							CrashReport crashReport = CrashReport.create(var12, "Colliding entity with block");
//							CrashReportSection crashReportSection = crashReport.addElement("Block being collided with");
//							CrashReportSection.addBlockInfo(crashReportSection, this.getLevel(), mutable, blockState);
//							throw new CrashException(crashReport);
//						}
//					}
//				}
//			}
//		}
//	}
}
