package br.ufsc.egc.attila.domain.repository;

import br.ufsc.egc.attila.domain.model.Asset;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import java.util.List;
import java.util.Optional;

/** Persistência de virtual worlds e do inventário de assets. */
public interface VirtualWorldRepository {

    VirtualWorld insert(VirtualWorld world);

    VirtualWorld update(VirtualWorld world);

    void delete(long id);

    Optional<VirtualWorld> findById(long id);

    Optional<VirtualWorld> findByUuid(String uuid);

    Optional<VirtualWorld> findByName(String name);

    List<VirtualWorld> findAll(String text);

    Asset insertAsset(Asset asset);

    Asset updateAsset(Asset asset);

    void deleteAsset(long assetId);

    List<Asset> assets(long virtualWorldId);
}
