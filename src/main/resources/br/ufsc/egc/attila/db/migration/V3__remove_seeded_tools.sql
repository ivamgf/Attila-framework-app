-- Remove as ferramentas assistivas que versões anteriores pré-cadastravam (na migração V2).
-- Só remove as que não foram usadas em nenhuma avaliação, para não perder dados do usuário.
DELETE FROM assistive_approaches
 WHERE uuid IN ('7b3c3f8e-1d2a-4e55-9a0f-0a1b2c3d4e01',
                '7b3c3f8e-1d2a-4e55-9a0f-0a1b2c3d4e02',
                '7b3c3f8e-1d2a-4e55-9a0f-0a1b2c3d4e03',
                '7b3c3f8e-1d2a-4e55-9a0f-0a1b2c3d4e04')
   AND id NOT IN (SELECT approach_id FROM evaluations WHERE approach_id IS NOT NULL);
