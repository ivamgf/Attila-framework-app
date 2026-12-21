package br.ufsc.egc.attila.application;

import br.ufsc.egc.attila.domain.exception.NotFoundException;
import br.ufsc.egc.attila.domain.exception.ReferencedRecordException;
import br.ufsc.egc.attila.domain.model.Asset;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import br.ufsc.egc.attila.domain.repository.EvaluationRepository;
import br.ufsc.egc.attila.domain.repository.TransactionRunner;
import br.ufsc.egc.attila.domain.repository.VirtualWorldRepository;
import br.ufsc.egc.attila.domain.validation.Validators;
import java.util.List;
import java.util.UUID;

/** Casos de uso do Mapeamento do Virtual World (fase 1): especificação e inventário. */
public class VirtualWorldService {

    private final VirtualWorldRepository worlds;
    private final EvaluationRepository evaluations;
    private final TransactionRunner tx;

    public VirtualWorldService(VirtualWorldRepository worlds, EvaluationRepository evaluations, TransactionRunner tx) {
        this.worlds = worlds;
        this.evaluations = evaluations;
        this.tx = tx;
    }

    public List<VirtualWorld> list(String text) {
        return worlds.findAll(text);
    }

    public VirtualWorld get(long id) {
        return worlds.findById(id).orElseThrow(() -> new NotFoundException("Virtual world", id));
    }

    /** Novo registro em branco, com identificador único gerado pelo sistema (RN02). */
    public static VirtualWorld blank() {
        return new VirtualWorld(null, UUID.randomUUID().toString(), null, null, null, null, null, null, null);
    }

    /** Salva após validar todos os campos (RN01). */
    public VirtualWorld save(VirtualWorld world) {
        Validators.validate(world).throwIfInvalid();
        return tx.inTransaction(() -> world.id() == null ? worlds.insert(world) : worlds.update(world));
    }

    /** RN03: exclusão bloqueada se houver avaliações que usam o virtual world. */
    public void delete(long id) {
        tx.run(() -> {
            long refs = evaluations.countByVirtualWorld(id);
            if (refs > 0) {
                throw new ReferencedRecordException("Virtual world", refs);
            }
            worlds.delete(id);
        });
    }

    public long usage(long id) {
        return evaluations.countByVirtualWorld(id);
    }

    public List<Asset> assets(long worldId) {
        return worlds.assets(worldId);
    }

    public Asset saveAsset(Asset asset) {
        Validators.validate(asset).throwIfInvalid();
        return tx.inTransaction(() -> asset.id() == null ? worlds.insertAsset(asset) : worlds.updateAsset(asset));
    }

    public void deleteAsset(long assetId) {
        tx.run(() -> worlds.deleteAsset(assetId));
    }
}
