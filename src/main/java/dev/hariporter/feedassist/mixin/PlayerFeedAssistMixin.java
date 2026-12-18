package dev.hariporter.feedassist.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hariporter.feedassist.FeedAssist;
import java.util.Comparator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PlayerFeedAssistMixin {
    @Unique private static final ThreadLocal<Boolean> feedassist$inside=new ThreadLocal<>();

    @WrapOperation(method="interactOn(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;interact(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"),
        require=1,allow=1)
    private InteractionResult feedassist$afterPermittedPrimary(Entity clicked,Player p,InteractionHand hand,Operation<InteractionResult> original) {
        if(!(p instanceof ServerPlayer server)||!(p.level() instanceof ServerLevel level)||!(clicked instanceof Animal target)
            ||!FeedAssist.enabled()||!p.isAlive()||p.isSpectator()||p.isShiftKeyDown()
            ||Boolean.TRUE.equals(feedassist$inside.get())
            ||!feedassist$ready(target,p.getItemInHand(hand))||!feedassist$allowed(server,level,target))return original.call(clicked,p,hand);
        ItemStack food=p.getItemInHand(hand).copy();
        feedassist$inside.set(true);
        try {
            // This is the original *once only*, after the real player interact veto.
            InteractionResult result=original.call(clicked,p,hand);
            if(result.consumesAction()&&target.isAlive()&&target.isInLove()&&target.getLoveCause()==server)
                feedassist$nearby(server,level,target,hand,food);
            return result;
        }finally{feedassist$inside.remove();}
    }

    @Unique private static void feedassist$nearby(ServerPlayer p,ServerLevel level,Animal target,InteractionHand hand,ItemStack food){
        int radius=FeedAssist.radius();
        double squared=(double)radius*radius;
        var list=level.getEntitiesOfClass(Animal.class,p.getBoundingBox().inflate(radius),
            a->a!=target&&a.distanceToSqr(p)<=squared&&feedassist$ready(a,food));
        list.sort(Comparator.comparingDouble(a->a.distanceToSqr(p)));
        int attempts=0;
        for(Animal a:list){
            ItemStack held=p.getItemInHand(hand);
            if(p.level()!=level||!p.isAlive()||p.isSpectator()||p.isShiftKeyDown()||held.isEmpty()
                ||!ItemStack.isSameItemSameComponents(food,held)||attempts>=FeedAssist.MAX_SECONDARY_ATTEMPTS)break;
            if(a.distanceToSqr(p)>squared||!feedassist$allowed(p,level,a)||!feedassist$ready(a,held))continue;
            attempts++;
            // Respect the same cancellable NeoForge entity-interaction hook before ANY feeding.
            // Direct mobInteract here is intentional upstream parity: no leashing, riding or
            // unrelated generic item fallbacks while auto-feeding a secondary animal.
            if(CommonHooks.onInteractEntity(p,a,hand)!=null)continue;
            held=p.getItemInHand(hand);
            if(p.level()!=level||!p.isAlive()||p.isSpectator()||p.isShiftKeyDown()
                ||held.isEmpty()||!ItemStack.isSameItemSameComponents(food,held))break;
            if(a.distanceToSqr(p)<=squared&&feedassist$allowed(p,level,a)&&feedassist$ready(a,held))a.mobInteract(p,hand);
        }
    }

    @Unique private static boolean feedassist$ready(Animal a,ItemStack food){
        if(!a.isAlive()||food.isEmpty()||a.isBaby()||a.getAge()!=0||!a.canFallInLove()||!a.isFood(food))return false;
        if(a instanceof TamableAnimal t&&!t.isTame())return false;
        return !(a instanceof AbstractHorse h)||h.isTamed();
    }

    @Unique private static boolean feedassist$allowed(ServerPlayer p,ServerLevel level,Animal a){
        if(a.level()!=level||p.level()!=level||!a.isAlive())return false;
        var pos=a.blockPosition();
        return level.hasChunkAt(pos)&&level.getWorldBorder().isWithinBounds(pos)&&p.mayInteract(level,pos);
    }
}
