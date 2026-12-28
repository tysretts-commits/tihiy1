package com.tihiy.mod;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(TihiyMod.ID)
public class TihiyMod {
    public static final String ID = "tihiy";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);

    public static final RegistryObject<EntityType<TihiyEntity>> TIHIY = ENTITIES.register("tihiy",
            () -> EntityType.Builder.of(TihiyEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build("tihiy"));

    public static final DeferredRegister<net.minecraft.world.item.Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ID);

    public static final RegistryObject<net.minecraft.world.item.Item> PHONE = ITEMS.register("phone",
            () -> new net.minecraft.world.item.Item(new net.minecraft.world.item.Item.Properties().stacksTo(1)));

    public TihiyMod() {
        Furniture.BLOCKS.register(FMLJavaModLoadingContext.get().getModEventBus());
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(this::attributes);
        Net.register();
        MinecraftForge.EVENT_BUS.register(Story.class);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(TIHIY.get(), TihiyEntity.attributes().build());
    }
}
