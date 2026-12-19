package dev.luminancy;

import com.google.gson.JsonObject;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.RegistryObject;

public final class VestmentsBench extends HorizontalDirectionalBlock {
  public static final BooleanProperty RIGHT = BooleanProperty.create("right");
  public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
  private static final String ID = "vestments_bench";
  public static final RegistryObject<VestmentsBench> BLOCK = Luminancy.BLOCKS.register(ID, VestmentsBench::new);
  public static final RegistryObject<Item> ITEM = Luminancy.ITEMS.register(ID, BenchItem::new);
  public static final RegistryObject<MenuType<BenchMenu>> MENU =
      Industry.MENUS.register(ID, () -> IForgeMenuType.create(BenchMenu::new));
  static final RegistryObject<Serializer> RECIPE = Luminancy.SERIALIZERS.register(ID, Serializer::new);
  static void register() {}

  private VestmentsBench() {
    super(Properties.copy(Blocks.DARK_OAK_PLANKS).noOcclusion().pushReaction(PushReaction.BLOCK));
    registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH)
        .setValue(RIGHT, false).setValue(COLOR, DyeColor.PURPLE));
  }

  @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
    builder.add(FACING, RIGHT, COLOR);
  }

  @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
    return Block.box(0, 0, 0, 16, 13, 16);
  }

  public static DyeColor color(ItemStack stack) {
    var tag = stack.getTagElement("BlockStateTag");
    return tag == null ? DyeColor.PURPLE : DyeColor.byName(tag.getString("color"), DyeColor.PURPLE);
  }

  static ItemStack colored(DyeColor dye) {
    ItemStack stack = new ItemStack(ITEM.get());
    stack.getOrCreateTagElement("BlockStateTag").putString("color", dye.getName());
    return stack;
  }

  @Override public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
    return colored(state.getValue(COLOR));
  }

  private static BlockPos partner(BlockPos pos, BlockState state) {
    Direction facing = state.getValue(FACING);
    return pos.relative(state.getValue(RIGHT) ? facing.getClockWise() : facing.getCounterClockWise());
  }

  static boolean complete(Level level, BlockPos pos) {
    if (!level.hasChunkAt(pos)) return false;
    BlockState state = level.getBlockState(pos);
    if (!state.is(BLOCK.get())) return false;
    BlockPos other = partner(pos, state);
    return level.hasChunkAt(other) && level.getBlockState(other) == state.cycle(RIGHT);
  }

  @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
    if (!level.isClientSide && !next.is(this)) {
      BlockPos other = partner(pos, state);
      if (level.getBlockState(other) == state.cycle(RIGHT)) level.removeBlock(other, false);
    }
    super.onRemove(state, level, pos, next, moving);
  }

  @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
      InteractionHand hand, BlockHitResult hit) {
    if (!complete(level, pos) || player.isSpectator()) return InteractionResult.FAIL;
    if (player instanceof ServerPlayer server) {
      if (!server.canReach(pos, 0) || !level.mayInteract(server, pos)) return InteractionResult.FAIL;
      BlockPos left = state.getValue(RIGHT) ? partner(pos, state) : pos;
      NetworkHooks.openScreen(server, new SimpleMenuProvider(
          (id, inv, p) -> new BenchMenu(id, inv, left), getName()), left);
    }
    return InteractionResult.sidedSuccess(level.isClientSide);
  }

  static boolean inReach(Player player, BlockPos left) {
    var level = player.level();
    if (!complete(level, left)) return false;
    BlockState state = level.getBlockState(left);
    return !state.getValue(RIGHT) && (player.canReach(left, 0) || player.canReach(partner(left, state), 0));
  }

  private static final class BenchItem extends BlockItem {
    BenchItem() { super(BLOCK.get(), new Item.Properties()); }

    @Override protected BlockState getPlacementState(BlockPlaceContext ctx) {
      BlockState state = BLOCK.get().defaultBlockState()
          .setValue(FACING, ctx.getHorizontalDirection().getOpposite()).setValue(COLOR, color(ctx.getItemInHand()));
      BlockPos left = ctx.getClickedPos(), right = partner(left, state);
      Level level = ctx.getLevel();
      Player player = ctx.getPlayer();
      if (!level.hasChunkAt(right) || !level.getWorldBorder().isWithinBounds(right)
          || !canPlace(ctx, state) || (player != null && (!player.mayUseItemAt(right, ctx.getClickedFace(), ctx.getItemInHand())
          || !level.mayInteract(player, right)))) return null;
      var second = BlockPlaceContext.at(ctx, right, ctx.getClickedFace());
      return level.getBlockState(right).canBeReplaced(second)
          && level.isUnobstructed(state.cycle(RIGHT), right,
              player == null ? CollisionContext.empty() : CollisionContext.of(player)) ? state : null;
    }

    @Override protected boolean placeBlock(BlockPlaceContext ctx, BlockState state) {
      var level = ctx.getLevel();
      BlockPos left = ctx.getClickedPos(), right = partner(left, state);
      BlockState before = level.getBlockState(left);
      if (!level.setBlock(left, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return false;
      if (!level.setBlock(right, state.cycle(RIGHT), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) {
        level.setBlock(left, before, Block.UPDATE_ALL);
        return false;
      }
      level.updateNeighborsAt(left, BLOCK.get());
      level.updateNeighborsAt(right, BLOCK.get());
      return true;
    }
  }

  private static final class Recipe extends ShapedRecipe {
    Recipe(ShapedRecipe source) {
      super(source.getId(), source.getGroup(), source.category(), source.getWidth(), source.getHeight(),
          source.getIngredients(), source.getResultItem(RegistryAccess.EMPTY), source.showNotification());
    }
    @Override public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
      for (int i = 0; i < grid.getContainerSize(); i++) {
        var dye = Fabric.infusedColor(grid.getItem(i));
        if (dye != null) return colored(dye);
      }
      return ItemStack.EMPTY;
    }
    @Override public RecipeSerializer<?> getSerializer() { return RECIPE.get(); }
  }

  static final class Serializer extends ShapedRecipe.Serializer {
    @Override public ShapedRecipe fromJson(ResourceLocation id, JsonObject json) {
      return new Recipe(super.fromJson(id, json));
    }
    @Override public ShapedRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
      return new Recipe(super.fromNetwork(id, buffer));
    }
  }
}
