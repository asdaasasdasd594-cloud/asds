def advertencia(usuario: str, mensaje: str, nivel: int = 1):
    colores = [0xFFF700, 0xFF8C00, 0xFF0000]
    color = colores[min(nivel-1, len(colores)-1)]
    embed = discord.Embed(title="⚠️ Advertencia", description=mensaje, color=color)
    embed.set_footer(text=f"Usuario: {usuario}")
    return embed

def registro(titulo: str, mensaje: str):
    embed = discord.Embed(title=f"📝 {titulo}", description=mensaje, color=0x00FFE7)
    return embed
import discord
from discord.ext import commands

import random
from typing import Optional

GRADIENTS = [0x00FFE7, 0x00BFFF, 0xFF00FF, 0xFF8C00, 0x8A2BE2]

def _color():
    return random.choice(GRADIENTS)

def estado(tipo: str):
    embed = discord.Embed(title=f"Estado: {tipo.upper()}", color=_color())
    return embed

def informacion(mensaje: str, progreso: int = 0):
    embed = discord.Embed(title="ℹ️ Información", description=mensaje, color=_color())
    embed.set_footer(text=f"Progreso: {progreso}%")
    return embed

def error(mensaje: str):
    embed = discord.Embed(title="❌ Error Detectado", description=mensaje, color=0xFF0000)
    return embed

def anuncio(titulo: str, mensaje: str, color_index: int = 0, image_link: Optional[str] = None):
    embed = discord.Embed(title=f"📢 {titulo}", description=mensaje, color=GRADIENTS[color_index])
    if image_link:
        embed.set_image(url=image_link)
    return embed

def soporte(usuario: str, mensaje: str, tipo: str):
    embed = discord.Embed(title=f"🎫 Ticket: {tipo}", description=mensaje, color=_color())
    embed.set_footer(text=f"Usuario: {usuario}")
    return embed

class Embeds(commands.Cog):
    def __init__(self, bot):
        self.bot = bot

async def setup(bot):
    await bot.add_cog(Embeds(bot))
