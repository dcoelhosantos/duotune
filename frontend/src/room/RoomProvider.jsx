import { useFrameworkInstance } from "../framework/instance";
import { RoomContext } from "./RoomContext";
import { useRoomConnection } from "./useRoom";
import { useRoomPlayback } from "./useRoomPlayback";

export default function RoomProvider({ children }) {
  const { isPartyTune, resolved } = useFrameworkInstance();
  const room = useRoomConnection(resolved && isPartyTune);
  const playback = useRoomPlayback(room);
  return (
    <RoomContext.Provider value={{ ...room, ...playback }}>
      {children}
    </RoomContext.Provider>
  );
}
