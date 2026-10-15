-- Reference station positions from OpenStreetMap; not the user's GPS position.
-- Source: Overpass railway station nodes in Lima, retrieved 2026-10-15; ODbL attribution in XML/docs.
begin;
alter table public.estaciones add column fuente_coordenadas text;
update public.estaciones e set latitud=v.latitud,longitud=v.longitud,fuente_coordenadas=v.fuente
from (values
 ('Villa El Salvador',-12.2069537,-76.9335222,'https://www.openstreetmap.org/node/5309263907'),
 ('Parque Industrial',-12.195949,-76.9401366,'https://www.openstreetmap.org/node/5309284750'),
 ('Pumacahua',-12.1823457,-76.9468845,'https://www.openstreetmap.org/node/5309271110'),
 ('Villa María',-12.1687866,-76.9506099,'https://www.openstreetmap.org/node/5309260996'),
 ('María Auxiliadora',-12.1607603,-76.9565974,'https://www.openstreetmap.org/node/5309211777'),
 ('San Juan',-12.1566917,-76.9652487,'https://www.openstreetmap.org/node/5309190298'),
 ('Atocongo',-12.1508622,-76.9794918,'https://www.openstreetmap.org/node/5309165050'),
 ('Jorge Chávez',-12.1425884,-76.9910092,'https://www.openstreetmap.org/node/5309119130'),
 ('Ayacucho',-12.1348601,-76.9968576,'https://www.openstreetmap.org/node/5309082018'),
 ('Cabitos',-12.12686,-77.0002828,'https://www.openstreetmap.org/node/5309032527'),
 ('Angamos',-12.110356,-77.0003817,'https://www.openstreetmap.org/node/5309007967'),
 ('San Borja Sur',-12.1006883,-77.001755,'https://www.openstreetmap.org/node/5308958331'),
 ('La Cultura',-12.0867325,-77.0037841,'https://www.openstreetmap.org/node/5308688295'),
 ('Nicolás Arriola',-12.0747256,-77.0111132,'https://www.openstreetmap.org/node/5308656759'),
 ('Gamarra',-12.0652802,-77.0123842,'https://www.openstreetmap.org/node/4214598769'),
 ('Miguel Grau',-12.0545266,-77.0130623,'https://www.openstreetmap.org/node/5308595101'),
 ('El Ángel',-12.0460947,-77.0097644,'https://www.openstreetmap.org/node/5308588785'),
 ('Presbítero Maestro',-12.041466,-77.0118992,'https://www.openstreetmap.org/node/5302541444'),
 ('Caja de Agua',-12.0277285,-77.0112038,'https://www.openstreetmap.org/node/5302564903'),
 ('Pirámide del Sol',-12.0181034,-77.0027868,'https://www.openstreetmap.org/node/5302565067'),
 ('Los Jardines',-12.0067742,-77.005493,'https://www.openstreetmap.org/node/5047084994'),
 ('Los Postes',-11.9960572,-77.0100059,'https://www.openstreetmap.org/node/5302565074'),
 ('San Carlos',-11.9849547,-77.0067756,'https://www.openstreetmap.org/node/2833979844'),
 ('San Martín',-11.9747322,-77.0001297,'https://www.openstreetmap.org/node/2833979885'),
 ('Santa Rosa',-11.9682742,-76.9936547,'https://www.openstreetmap.org/node/5307198412'),
 ('Bayóvar',-11.9595662,-76.987438,'https://www.openstreetmap.org/node/5302585870')
) as v(nombre,latitud,longitud,fuente) where e.nombre=v.nombre;
notify pgrst, 'reload schema';
commit;
