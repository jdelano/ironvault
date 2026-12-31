package dev.ironvault.item;

import dev.ironvault.menu.PatternEditorMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Opens the Pattern Editor's window, where encoded patterns are changed in bulk (see {@link PatternEditorMenu}). */
public class PatternEditorItem extends Item {
    public PatternEditorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new PatternEditorMenu(id, inventory),
                    Component.translatable("item.ironvault.pattern_editor")));
        }
        return InteractionResult.SUCCESS;
    }
}
