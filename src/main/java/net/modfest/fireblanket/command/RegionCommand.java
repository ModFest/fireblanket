package net.modfest.fireblanket.command;

import com.google.common.collect.Iterables;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongIterators;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.arguments.blocks.BlockPredicateArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.modfest.fireblanket.Fireblanket;
import net.modfest.fireblanket.compat.WorldEditCompat;
import net.modfest.fireblanket.world.render_regions.RegionSyncRequest;
import net.modfest.fireblanket.world.render_regions.RenderRegion;
import net.modfest.fireblanket.world.render_regions.RenderRegion.Mode;
import net.modfest.fireblanket.world.render_regions.RenderRegions;
import net.modfest.fireblanket.world.render_regions.RenderRegionsState;

import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

import static net.minecraft.commands.CommandPermissionLevels.LEVEL_OWNERS;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class RegionCommand {
	private static final Predicate<CommandSourceStack> WORLDEDIT = CommandUtils.requireMod("worldedit");
	public static final SuggestionProvider<CommandSourceStack> SUGGESTIONS_REGION_NAMES = SuggestionProviders.serverOnly((_, ctx, builder) -> {
		for (String name : getRegionSuggestions(ctx)) {
			if (name.startsWith(builder.getRemaining())) {
				builder.suggest(name);
			}
		}
		return builder.buildFuture();
	});

	public static void init(LiteralArgumentBuilder<CommandSourceStack> base, CommandBuildContext access) {
		base.then(literal("region")
			.requires(Commands.hasPermission(LEVEL_OWNERS))
			.then(literal("add")
				.then(argument("name", StringArgument.string())
					.then(addBranch("deny", Mode.DENY))
					.then(addBranch("exclusive", Mode.EXCLUSIVE))
					.then(addBranch("allow", Mode.ALLOW))
				)
			)
			.then(literal("redefine")
				.then(argument("name", StringArgument.string())
					.suggests(SUGGESTIONS_REGION_NAMES)
					.then(literal("from")
						.then(literal("worldedit")
							.requires(WORLDEDIT)
							.executes(ctx -> {
								String name = StringArgument.getString(ctx, "name");
								BoundingBox box = WorldEditCompat.getSelection(ctx);
								RenderRegion ol = getRegion(ctx);
								RenderRegions regions = getRegions(ctx);
								RenderRegion nw = new RenderRegion(box.minX(), box.minY(), box.minZ(),
									box.maxX(), box.maxY(), box.maxZ(),
									ol.mode());
								regions.redefine(name, nw);
								ctx.getSource().sendSuccess(() -> Component.literal("Redefined region " + name), true);
								return 1;
							})
						)
					)
					.then(argument("corner1", BlockPosArgument.blockPos())
						.then(argument("corner2", BlockPosArgument.blockPos())
							.executes(ctx -> {
								String name = StringArgument.getString(ctx, "name");
								BlockPos min = BlockPosArgument.getBlockPos(ctx, "corner1");
								BlockPos max = BlockPosArgument.getBlockPos(ctx, "corner2");
								RenderRegion ol = getRegion(ctx);
								RenderRegions regions = getRegions(ctx);
								RenderRegion nw = new RenderRegion(min.getX(), min.getY(), min.getZ(),
									max.getX(), max.getY(), max.getZ(),
									ol.mode());
								regions.redefine(name, nw);
								ctx.getSource().sendSuccess(() -> Component.literal("Redefined region " + name), true);
								return 1;
							})
						)
					)
				)
			)
			.then(literal("meta")
				.then(argument("name", StringArgument.word())
					.suggests(SUGGESTIONS_REGION_NAMES)
					.then(literal("entityType")
						.then(literal("bounded")
							.then(argument("value", BooleanArgument.bool())
								.executes(passThroughBoolean(RenderRegions::setEntityTypeBoxBounded))
							)
							.executes(printBoolean("EntityBounded", RenderRegions::getEntityTypeBoxBounded))
						)
						.then(literal("inverted")
							.then(argument("value", BooleanArgument.bool())
								.executes(passThroughBoolean(RenderRegions::setEntityTypeAttachmentsInverted))
							)
							.executes(printBoolean("EntityInverted", RenderRegions::getEntityTypeAttachmentsInverted))
						)
					)
					.then(literal("beType")
						.then(literal("bounded")
							.then(argument("value", BooleanArgument.bool())
								.executes(passThroughBoolean(RenderRegions::setBeTypeBoxBounded))
							)
							.executes(printBoolean("BeBounded", RenderRegions::getBeTypeBoxBounded))
						)
						.then(literal("inverted")
							.then(argument("value", BooleanArgument.bool())
								.executes(passThroughBoolean(RenderRegions::setBeTypeAttachmentsInverted))
							)
							.executes(printBoolean("BeInverted", RenderRegions::getBeTypeAttachmentsInverted))
						)
					)
				)
			)
			.then(applyBranch(true))
			.then(applyBranch(false))
			.then(literal("select")
				.requires(WORLDEDIT)
				.then(argument("name", StringArgument.string())
					.suggests(SUGGESTIONS_REGION_NAMES)
					.executes(ctx -> {
						RenderRegion r = getRegion(ctx);
						WorldEditCompat.setSelection(ctx, new BoundingBox(r.minX(), r.minY(), r.minZ(), r.maxX(), r.maxY(), r.maxZ()));
						return 1;
					})
				)
			)
			.then(literal("destroy")
				.then(literal("everything")
					.executes(ctx -> {
						if (!FabricLoader.getInstance().isDevelopmentEnvironment()) {
							throw CommandUtils.GENERIC_EXCEPTION.create(Component.literal("Cowardly refusing to destroy everything outside of a dev env"));
						}
						RenderRegions regions = getRegions(ctx);
						int count = regions.getRegionsByName().size();
						regions.clear();
						ctx.getSource().sendSuccess(() -> Component.literal("Destroyed " + count + " region" + (count == 1 ? "" : "s")), true);
						return count;
					})
				)
				.then(argument("name", StringArgument.string())
					.suggests(SUGGESTIONS_REGION_NAMES)
					.executes(ctx -> {
						RenderRegion r = getRegion(ctx);
						RenderRegions regions = getRegions(ctx);
						regions.remove(r);
						ctx.getSource().sendSuccess(() -> Component.literal("Destroyed region " + StringArgument.getString(ctx, "name")), true);
						return 1;
					})
				)
			)
			.then(literal("list")
				.executes(ctx -> {
					RenderRegions regions = getRegions(ctx);
					int size = regions.getRegionsByName().size();
					if (size == 1) {
						ctx.getSource().sendSystemMessage(Component.literal("§lThere is 1 region defined"));
					} else {
						ctx.getSource().sendSystemMessage(Component.literal("§lThere are " + size + " regions defined"));
					}
					for (var en : regions.getRegionsByName().entrySet()) {
						RenderRegion r = en.getValue();
						int ea = regions.getEntityAttachments(en.getValue()).size();
						int ba = regions.getBlockAttachments(en.getValue()).size();
						int eta = regions.getEntityTypeAttachments(en.getValue()).size();
						int beta = regions.getBlockEntityTypeAttachments(en.getValue()).size();
						String mode = switch (r.mode()) {
							case ALLOW -> "§aallow";
							case DENY -> "§cdeny";
							case EXCLUSIVE -> "§bexclusive";
							case UNKNOWN -> "§dunknown";
						};
						ctx.getSource().sendSystemMessage(Component.literal("- §d§o" + en.getKey() + "§r " + mode + "§r (" + ea + "E, " + ba + "B, " + eta + "Et, " + beta + "BEt)"));
						ctx.getSource().sendSystemMessage(Component.literal("  " + r.minX() + ", " + r.minY() + ", " + r.minZ() + " → " + r.maxX() + ", " + r.maxY() + ", " + r.maxZ()));
					}
					return 1;
				})
			)
			.then(literal("query")
				.then(argument("name", StringArgument.string())
					.suggests(SUGGESTIONS_REGION_NAMES)
					.executes(ctx -> {
						RenderRegion r = getRegion(ctx);
						RenderRegions regions = getRegions(ctx);
						String mn = r.mode().name();
						ctx.getSource().sendSystemMessage(Component.literal(mn.charAt(0) + mn.toLowerCase(Locale.ROOT).substring(1) + " region " + StringArgument.getString(ctx, "name")));
						ctx.getSource().sendSystemMessage(Component.literal(r.minX() + ", " + r.minY() + ", " + r.minZ() + " → " + r.maxX() + ", " + r.maxY() + ", " + r.maxZ()));
						var ea = regions.getEntityAttachments(r);
						if (!ea.isEmpty()) {
							ctx.getSource().sendSystemMessage(Component.literal(ea.size() + " entity attachment" + (ea.size() == 1 ? "" : "s") + ":"));
							for (UUID id : ea) {
								Entity e = ctx.getSource().getLevel().getEntity(id);
								if (e == null) {
									ctx.getSource().sendSystemMessage(Component.literal("  - " + id + " (unknown)"));
								} else {
									ctx.getSource().sendSystemMessage(Component.literal("  - " + id + " (" + BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()) + " @ " + e.position() + ")"));
								}
							}
						}
						var ba = regions.getBlockAttachments(r);
						if (!ba.isEmpty()) {
							BlockPos.MutableBlockPos mut = new BlockPos.MutableBlockPos();
							ctx.getSource().sendSystemMessage(Component.literal(ba.size() + " block attachment" + (ba.size() == 1 ? "" : "s") + ":"));
							for (long posl : ba) {
								mut.set(posl);
								BlockEntity be = ctx.getSource().getLevel().getBlockEntity(mut);
								if (be == null) {
									ctx.getSource().sendSystemMessage(Component.literal("  - " + mut.toShortString() + " (unknown)"));
								} else {
									ctx.getSource().sendSystemMessage(Component.literal("  - " + mut.toShortString() + " (" + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()) + ")"));
								}
							}
						}
						var eta = regions.getEntityTypeAttachments(r);
						if (!eta.isEmpty()) {
							ctx.getSource().sendSystemMessage(Component.literal(eta.size() + " entity type attachment" + (eta.size() == 1 ? "" : "s") + ":"));
							for (Identifier id : eta) {
								ctx.getSource().sendSystemMessage(Component.literal("  - " + id));
							}
						}
						var beta = regions.getBlockEntityTypeAttachments(r);
						if (!beta.isEmpty()) {
							ctx.getSource().sendSystemMessage(Component.literal(beta.size() + " block entity type attachment" + (beta.size() == 1 ? "" : "s") + ":"));
							for (Identifier id : beta) {
								ctx.getSource().sendSystemMessage(Component.literal("  - " + id));
							}
						}
						if (ea.isEmpty() && ba.isEmpty() && eta.isEmpty() && beta.isEmpty()) {
							if (r.mode() == Mode.DENY) {
								ctx.getSource().sendSystemMessage(Component.literal("No attachments, will cause all entities and block entities to not render unless added to an overlapping allow/exclusive region"));
							} else {
								ctx.getSource().sendSystemMessage(Component.literal("No attachments, won't do anything"));
							}
						}
						return 1;
					})
				)
			)
			.then(literal("resync")
				.requires(CommandUtils.requirePlayer())
				.executes(ctx -> {
					Fireblanket.fullRegionSync(ctx.getSource().getLevel(), ctx.getSource().getPlayerOrException().connection::send);
					return 1;
				})
			)
			.then(literal("ignore")
				.requires(CommandUtils.requirePlayer())
				.then(argument("name", StringArgument.string())
					.suggests(SUGGESTIONS_REGION_NAMES)
					.executes(ctx -> {
						var req = new RegionSyncRequest.DestroyRegion(StringArgument.getString(ctx, "name"));
						ServerPlayNetworking.send(ctx.getSource().getPlayer(), req);
						return 1;
					})
				)
				.executes(ctx -> {
					var req = new RegionSyncRequest.Reset(true);
					ServerPlayNetworking.send(ctx.getSource().getPlayer(), req);
					return 1;
				})
			)
		);
	}

	private static ArgumentBuilder<CommandSourceStack, ?> addBranch(String arg, RenderRegion.Mode mode) {
		return literal(arg)
			.then(literal("from")
				.then(literal("worldedit")
					.requires(WORLDEDIT)
					.executes(ctx -> {
						BoundingBox box = WorldEditCompat.getSelection(ctx);
						RenderRegion rr = new RenderRegion(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ(), mode);
						return addRegion(ctx, rr);
					})
				)
				.then(literal("region")
					.then(argument("src-name", StringArgument.string())
						.suggests(SUGGESTIONS_REGION_NAMES)
						.executes(ctx -> {
							RenderRegion src = getRegion(ctx, "src-name");
							RenderRegion rr = new RenderRegion(src.minX(), src.minY(), src.minZ(), src.maxX(), src.maxY(), src.maxZ(), mode);
							return addRegion(ctx, rr);
						})
					)
				)
			)
			.then(argument("corner1", BlockPosArgument.blockPos())
				.then(argument("corner2", BlockPosArgument.blockPos())
					.executes(ctx -> {
						BlockPos min = BlockPosArgument.getBlockPos(ctx, "corner1");
						BlockPos max = BlockPosArgument.getBlockPos(ctx, "corner2");
						RenderRegion rr = new RenderRegion(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ(), mode);
						return addRegion(ctx, rr);
					})
				)
			);
	}

	private static ArgumentBuilder<CommandSourceStack, ?> applyBranch(boolean attach) {
		return literal(attach ? "attach" : "detach")
			.then(argument("name", StringArgument.string())
				.suggests(SUGGESTIONS_REGION_NAMES)
				.then(literal("everything")
					.then(literal("from")
						.then(literal("region")
							.then(argument("src-name", StringArgument.string())
								.suggests(SUGGESTIONS_REGION_NAMES)
								.executes(ctx -> {
									String name = StringArgument.getString(ctx, "name");
									RenderRegions rr = getRegions(ctx);
									RenderRegion r1 = getRegion(ctx);
									RenderRegion r2 = getRegion(ctx, "src-name");
									if (r1 == r2 && attach)
										throw CommandUtils.GENERIC_EXCEPTION.create(Component.literal("All of the objects in " + name + " are already attached to " + name + "… wait…"));
									applyEntitiesByIdToRegion(ctx, r -> rr.getEntityAttachments(r2), attach);
									applyBlocksToRegion(ctx, () -> {
										BlockPos.MutableBlockPos mut = new BlockPos.MutableBlockPos();
										LongIterator li = LongIterators.asLongIterator(rr.getBlockAttachments(r2).iterator());
										return new Iterator<>() {
											@Override
											public boolean hasNext() {
												return li.hasNext();
											}

											@Override
											public BlockPos next() {
												mut.set(li.nextLong());
												return mut;
											}
										};
									}, null, attach);
									return 1;
								})
							)
							.executes(ctx -> {
								return 1;
							})
						)
					)
					.executes(ctx -> {
						if (attach) {
							throw CommandUtils.GENERIC_EXCEPTION.create(Component.literal("Cowardly refusing to attach every single block and entity to this region"));
						}
						RenderRegion r = getRegion(ctx);
						RenderRegions regions = getRegions(ctx);
						int count = regions.detachAll(r);
						ctx.getSource().sendSuccess(() -> Component.literal("Detached " + count + " object" + (count == 1 ? "" : "s") + " from region " + StringArgument.getString(ctx, "name")), true);
						return count;
					})
				)
				.then(literal("entities")
					.then(literal("in")
						.then(literal("region")
							.then(argument("src-name", StringArgument.string())
								.suggests(SUGGESTIONS_REGION_NAMES)
								.executes(ctx -> {
									return applyEntitiesToRegion(ctx, r -> ctx.getSource().getLevel().getEntities(null, getRegion(ctx, "src-name").toBox()), attach);
								})
							)
							.executes(ctx -> {
								return applyEntitiesToRegion(ctx, r -> ctx.getSource().getLevel().getEntities(null, r.toBox()), attach);
							})
						)
						.then(literal("worldedit")
							.requires(WORLDEDIT)
							.executes(ctx -> {
								return applyEntitiesToRegion(ctx, r -> ctx.getSource().getLevel().getEntities(null, toBox(WorldEditCompat.getSelection(ctx))), attach);
							})
						)
					)
					.then(literal("from")
						.then(literal("region")
							.then(argument("src-name", StringArgument.string())
								.suggests(SUGGESTIONS_REGION_NAMES)
								.executes(ctx -> {
									return applyEntitiesToRegion(ctx, r -> ctx.getSource().getLevel().getEntities(null, getRegion(ctx, "src-name").toBox()), attach);
								})
							)
						)
					)
					.then(argument("entities", EntityArgument.entities())
						.executes(ctx -> {
							return applyEntitiesToRegion(ctx, r -> EntityArgument.getEntities(ctx, "entities"), attach);
						})
					)
				)
				.then(literal("block")
					.then(argument("position", BlockPosArgument.blockPos())
						.executes(ctx -> {
							RenderRegion r = getRegion(ctx);
							RenderRegions regions = getRegions(ctx);
							BlockPos pos = BlockPosArgument.getBlockPos(ctx, "position");
							if (attach) {
								regions.attachBlock(r, pos.asLong());
							} else {
								regions.detachBlock(r, pos.asLong());
							}
							ctx.getSource().sendSuccess(() -> Component.literal("Attached block at " + pos.toShortString() + " to region " + StringArgument.getString(ctx, "name")), true);
							return 1;
						})
					)
				)
				.then(literal("blocks")
					.then(literal("in")
						.then(literal("worldedit")
							.requires(WORLDEDIT)
							.then(argument("filter", BlockPredicateArgument.blockPredicate())
								.executes(ctx -> {
									return applyBlocksToRegion(ctx, WorldEditCompat.getSelection(ctx), BlockPredicateArgument.getBlockPredicate(ctx, "filter"), attach);
								})
							)
							.then(literal("entities")
								.executes(ctx -> {
									return applyBlocksToRegion(ctx, WorldEditCompat.getSelection(ctx), cbp -> cbp.getEntity() != null, attach);
								})
							)
							.executes(ctx -> {
								return applyBlocksToRegion(ctx, WorldEditCompat.getSelection(ctx), null, attach);
							})
						)
					)
					.then(argument("corner1", BlockPosArgument.blockPos())
						.then(argument("corner2", BlockPosArgument.blockPos())
							.then(literal("entities")
								.executes(ctx -> {
									BlockPos corner1 = BlockPosArgument.getBlockPos(ctx, "corner1");
									BlockPos corner2 = BlockPosArgument.getBlockPos(ctx, "corner2");
									return applyBlocksToRegion(ctx, BoundingBox.fromCorners(corner1, corner2), cbp -> cbp.getEntity() != null, attach);
								})
							)
							.then(argument("filter", BlockPredicateArgument.blockPredicate())
								.executes(ctx -> {
									BlockPos corner1 = BlockPosArgument.getBlockPos(ctx, "corner1");
									BlockPos corner2 = BlockPosArgument.getBlockPos(ctx, "corner2");
									return applyBlocksToRegion(ctx, BoundingBox.fromCorners(corner1, corner2), BlockPredicateArgument.getBlockPredicate(ctx, "filter"), attach);
								})
							)
							.executes(ctx -> {
								BlockPos corner1 = BlockPosArgument.getBlockPos(ctx, "corner1");
								BlockPos corner2 = BlockPosArgument.getBlockPos(ctx, "corner2");
								return applyBlocksToRegion(ctx, BoundingBox.fromCorners(corner1, corner2), null, attach);
							})
						)
					)
				)
				.then(literal("be-type")
					.then(argument("type", ResourceArgument.resource(Registries.BLOCK_ENTITY_TYPE))
						.executes(ctx -> {
							RenderRegion r = getRegion(ctx);
							RenderRegions regions = getRegions(ctx);
							Identifier id = ResourceArgument.getResource(ctx, "type", Registries.BLOCK_ENTITY_TYPE).key().identifier();
							if (attach) {
								regions.attachBlockEntityType(r, id);
							} else {
								regions.detachBlockEntityType(r, id);
							}
							ctx.getSource().sendSuccess(() -> Component.literal("Attached block entity type " + id + " to region " + StringArgument.getString(ctx, "name")), true);
							return 1;
						})
					)
				)
				.then(literal("entity-type")
					.then(argument("type", ResourceArgument.resource(Registries.ENTITY_TYPE))
						.executes(ctx -> {
							RenderRegion r = getRegion(ctx);
							RenderRegions regions = getRegions(ctx);
							Identifier id = ResourceArgument.getResource(ctx, "type", Registries.ENTITY_TYPE).key().identifier();
							if (attach) {
								regions.attachEntityType(r, id);
							} else {
								regions.detachEntityType(r, id);
							}
							ctx.getSource().sendSuccess(() -> Component.literal("Attached entity type " + id + " to region " + StringArgument.getString(ctx, "name")), true);
							return 1;
						})
					)
				)
			);
	}

	private static AABB toBox(BoundingBox bb) {
		return new AABB(bb.minX(), bb.minY(), bb.minZ(),
			bb.maxX(), bb.maxY(), bb.maxZ());
	}

	private static Iterable<BlockPos> iterate(BoundingBox region) {
		return BlockPos.betweenClosed(region.minX(), region.minY(), region.minZ(),
			region.maxX(), region.maxY(), region.maxZ());
	}

	private interface EntitySource {
		Iterable<? extends Entity> supply(RenderRegion region) throws CommandSyntaxException;
	}

	private interface UUIDSource {
		Iterable<UUID> supply(RenderRegion region) throws CommandSyntaxException;
	}

	private static int applyBlocksToRegion(CommandContext<CommandSourceStack> ctx, BoundingBox region, Predicate<BlockInWorld> pred, boolean attach) throws CommandSyntaxException {
		return applyBlocksToRegion(ctx, iterate(region), pred, attach);
	}

	private static int applyBlocksToRegion(CommandContext<CommandSourceStack> ctx, Iterable<BlockPos> region, Predicate<BlockInWorld> pred, boolean attach) throws CommandSyntaxException {
		RenderRegion r = getRegion(ctx);
		RenderRegions regions = getRegions(ctx);
		int count = 0;
		for (BlockPos bp : region) {
			if (pred == null || pred.test(new BlockInWorld(ctx.getSource().getLevel(), bp, false))) {
				if (attach) {
					regions.attachBlock(r, bp.asLong());
					count++;
				} else if (regions.detachBlock(r, bp.asLong())) {
					count++;
				}
			}
		}
		final int fcount = count;
		if (attach) {
			if (count == 0) {
				throw CommandUtils.GENERIC_EXCEPTION.create(Component.literal("None of the blocks matched the filter"));
			} else {
				ctx.getSource().sendSuccess(() -> Component.literal("Attached " + fcount + " block" + (fcount == 1 ? "" : "s") + " to region " + StringArgument.getString(ctx, "name")), true);
			}
		} else {
			if (count == 0) {
				throw CommandUtils.GENERIC_EXCEPTION.create(Component.literal("None of those blocks are attached to the region"));
			} else {
				ctx.getSource().sendSuccess(() -> Component.literal("Detached " + fcount + " block" + (fcount == 1 ? "" : "s") + " from region " + StringArgument.getString(ctx, "name")), true);
			}
		}
		return count;
	}

	private static int applyEntitiesToRegion(CommandContext<CommandSourceStack> ctx, EntitySource src, boolean attach) throws CommandSyntaxException {
		return applyEntitiesByIdToRegion(ctx, r -> Iterables.transform(src.supply(r), Entity::getUUID), attach);
	}

	private static int applyEntitiesByIdToRegion(CommandContext<CommandSourceStack> ctx, UUIDSource src, boolean attach) throws CommandSyntaxException {
		RenderRegion r = getRegion(ctx);
		RenderRegions regions = getRegions(ctx);
		int count = 0;
		boolean anything = false;
		for (UUID id : src.supply(r)) {
			anything = true;
			if (attach) {
				regions.attachEntity(r, id);
				count++;
			} else if (regions.detachEntity(r, id)) {
				count++;
			}
		}
		final int fcount = count;
		if (attach) {
			ctx.getSource().sendSuccess(() -> Component.literal("Attached " + fcount + " entit" + (fcount == 1 ? "y" : "ies") + " to region " + StringArgument.getString(ctx, "name")), true);
		} else {
			if (count == 0) {
				if (anything) {
					throw CommandUtils.GENERIC_EXCEPTION.create(Component.literal("None of those entities are attached to the region"));
				} else {
					throw CommandUtils.GENERIC_EXCEPTION.create(Component.literal("No entities were specified"));
				}
			} else {
				ctx.getSource().sendSuccess(() -> Component.literal("Detached " + fcount + " entit" + (fcount == 1 ? "y" : "ies") + " from region " + StringArgument.getString(ctx, "name")), true);
			}
		}
		return count;
	}

	public static <T extends SuggestionContext> Collection<String> getRegionSuggestions(CommandContext<T> ctx) {
		if (!(ctx.getSource().level() instanceof ServerLevel level)) return List.of();
		return RenderRegionsState.get(level).getRegions().getRegionsByName().keySet();
	}

	public static RenderRegions getRegions(CommandContext<CommandSourceStack> ctx) {
		return RenderRegionsState.get(ctx.getSource().getLevel()).getRegions();
	}

	private static RenderRegion getRegion(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		return getRegion(ctx, "name");
	}

	private static RenderRegion getRegion(CommandContext<CommandSourceStack> ctx, String tgt) throws CommandSyntaxException {
		String name = StringArgument.getString(ctx, tgt);
		RenderRegion r = getRegions(ctx).getByName(name);
		if (r == null)
			throw CommandUtils.GENERIC_EXCEPTION.create(Component.literal("No render region with name \"" + name + "\" exists"));
		return r;
	}

	public static int addRegion(CommandContext<CommandSourceStack> ctx, RenderRegion rr) throws CommandSyntaxException {
		String name = StringArgument.getString(ctx, "name");
		RenderRegions regions = RegionCommand.getRegions(ctx);
		if (regions.getByName(name) != null) {
			throw CommandUtils.GENERIC_EXCEPTION.create(Component.literal("A region with that name already exists"));
		}
		regions.add(name, rr);
		ctx.getSource().sendSuccess(() -> Component.literal("Created new " + rr.mode().name().toLowerCase(Locale.ROOT) + " region " + name), true);
		return 1;
	}

	// Why duplicate code?
	private static Command<CommandSourceStack> passThroughBoolean(
		ObjObjBoolTriConsumer<RenderRegions, RenderRegion> triConsumer
	) {
		return ctx -> {
			RenderRegion r = getRegion(ctx);
			RenderRegions regions = getRegions(ctx);
			boolean value = BooleanArgument.getBool(ctx, "value");

			triConsumer.consume(regions, r, value);
			return 1;
		};
	}

	private static Command<CommandSourceStack> printBoolean(
		String name,
		BiPredicate<RenderRegions, RenderRegion> toValue
	) {
		return ctx -> {
			RenderRegion r = getRegion(ctx);
			RenderRegions regions = getRegions(ctx);
			boolean value = toValue.test(regions, r);

			ctx.getSource().sendSuccess(() -> Component.nullToEmpty(name + ": " + value), false);

			return 1;
		};
	}

	@FunctionalInterface
	private interface ObjObjBoolTriConsumer<I1, I2> {
		void consume(I1 i1, I2 i2, boolean i3);
	}
}
